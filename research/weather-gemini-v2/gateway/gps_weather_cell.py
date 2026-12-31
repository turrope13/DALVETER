"""Opt-in LOCAL LAB for weather at a coarse GPS cell. No listener or live fetch at import.
The ordinary region-only main/handler remains unchanged. The caller must enforce separate
user consent on Android and provide a controlled HTTPS transport before any deployment.
Only canonical 0.01-degree cells (~1.1 km latitude) are accepted, not raw GPS or user IDs.
"""
from dataclasses import dataclass
from decimal import Decimal
from pathlib import Path
import re
import threading
import urllib.parse

from weather_cache import WeatherCache, handler_factory, UNAVAILABLE, MS_HOUR

GPS_SCHEMA = 3
GPS_PREFIX = 'met_gps_cell_'
GPS_INVALID = {'error': 'invalid_gps_cell_or_request', 'schemaVersion': GPS_SCHEMA}
CELL_RE = re.compile(r'-?(?:0|[1-9][0-9]{0,2})\.[0-9]{2}\Z')
GPS_PATH = '/v2/weather/gps'
RETENTION_MS = 48 * MS_HOUR


def _canonical(value: str, lower: Decimal, upper: Decimal, inclusive_upper: bool) -> bool:
    if not isinstance(value, str) or not CELL_RE.fullmatch(value) or value == '-0.00':
        return False
    x = Decimal(value)
    return lower <= x <= upper if inclusive_upper else lower <= x < upper


@dataclass(frozen=True)
class GpsCell:
    latitude: str
    longitude: str
    def __post_init__(self):
        if not (_canonical(self.latitude, Decimal('-90'), Decimal('90'), True) and
                _canonical(self.longitude, Decimal('-180'), Decimal('180'), False)):
            raise ValueError('Noncanonical coarse cell')
    @property
    def key(self) -> str:
        return f'{GPS_PREFIX}{self.latitude}_{self.longitude}'
    def center(self) -> dict:
        return {'lat': self.latitude, 'lon': self.longitude, 'label': 'Приблизительная геопозиция', 'tz': None}


def parse_gps_target(request_target: str) -> GpsCell | None:
    if not request_target or len(request_target) > 100 or any(ord(c) < 33 or ord(c) > 126 for c in request_target):
        return None
    try:
        p = urllib.parse.urlsplit(request_target)
        if p.scheme or p.netloc or p.fragment or p.path != GPS_PATH:
            return None
        # No percent escapes, duplicate fields, aliases, raw precision, IDs or arbitrary destinations.
        if '%' in p.query or '+' in p.query:
            return None
        items = urllib.parse.parse_qsl(p.query, keep_blank_values=True, strict_parsing=True, max_num_fields=2)
        if len(items) != 2 or set(k for k, _ in items) != {'lat','lon'}:
            return None
        params = dict(items)
        return GpsCell(params['lat'], params['lon'])
    except (ValueError, KeyError):
        return None


class GpsCellCache(WeatherCache):
    """Bounded optional cell cache sharing existing durable global reservation DB.
    Only coarse coordinates are retained, no association with user/IP/device. Old rows are
    reclaimed opportunistically on admissions only after reservation and expiry elapse.
    """
    def __init__(self, path, fetch, clock, max_cells: int = 512):
        if type(max_cells) is not int or not 1 <= max_cells <= 512:
            raise ValueError('Invalid cell cap')
        self.max_cells = max_cells
        self._member_lock = threading.Lock()
        self._members: dict[str, int] = {}
        super().__init__(path, {}, fetch, clock)

    def get(self, region: str):
        # Never let the optional lab act as a generic region/URL passthrough.
        return 400, GPS_INVALID

    def get_cell(self, cell: GpsCell):
        if not isinstance(cell, GpsCell):
            return 400, GPS_INVALID
        k = cell.key
        with self._member_lock:
            if k not in self._members:
                if len(self._members) >= 32:
                    return 503, UNAVAILABLE
                self.centers[k] = cell.center()
                self._members[k] = 0
            self._members[k] += 1
        try:
            return super().get(k)
        finally:
            with self._member_lock:
                self._members[k] -= 1
                if self._members[k] == 0:
                    self._members.pop(k)
                    self.centers.pop(k)

    def _admit_reservation(self, con, region, row, now):
        if not region.startswith(GPS_PREFIX):
            return False
        if row is not None:
            return True
        # This executes inside existing BEGIN IMMEDIATE before reserving any new upstream request.
        con.execute("DELETE FROM cache WHERE region GLOB 'met_gps_cell_*' AND next_allowed<=? AND COALESCE(expires,0)<=? AND COALESCE(fetched,0)<=?", (now, now, now - RETENTION_MS))
        n = con.execute("SELECT COUNT(*) FROM cache WHERE region GLOB 'met_gps_cell_*'").fetchone()[0]
        return n < self.max_cells

    def _envelope(self, row, region, now):
        base = super()._envelope(row, region, now)
        if base is None:
            return None
        center = self.centers[region]
        base.pop('regionId')
        base['schemaVersion'] = GPS_SCHEMA
        base['targetKind'] = 'GPS_CELL'
        base['locationId'] = region
        base['latitude'] = center['lat']
        base['longitude'] = center['lon']
        return base


def gps_handler_factory(region_cache: WeatherCache, gps_cache: GpsCellCache):
    """Explicit lab handler; original region-only handler and CLI never enable GPS."""
    if Path(region_cache.path).resolve() != Path(gps_cache.path).resolve():
        raise ValueError('GPS and region must share the global-rate database')
    BaseHandler = handler_factory(region_cache)
    class Handler(BaseHandler):
        def do_GET(self):
            target = self.path
            # Absolute URI or malformed path remains rejected by the ordinary strict parser.
            if target == GPS_PATH or target.startswith(GPS_PATH + '?'):
                cell = parse_gps_target(target)
                status, payload = gps_cache.get_cell(cell) if cell is not None else (400, GPS_INVALID)
                self._write_json(status, payload)
                return
            super().do_GET()
    return Handler
