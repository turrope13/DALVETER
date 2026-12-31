"""DALVETER Weather Gateway (MET Norway Locationforecast 2.0) — hardened loopback-only server.

Evolved from donor weather_cache.py (git blob 9f4347c4a5386b08117efa3a46782e26aa4731ee).
Key guarantees preserved & strengthened:
- Loopback-only (127.0.0.1) by default; disabled unless DALVETER_MET_OWNER_ACCEPTED=1 and
  DALVETER_MET_CACHE_PATH are explicitly provided. No public listener in tests or default CLI.
- Fixed allowlist of 83 public reference city centers (RU-*); never accepts GPS, arbitrary URLs,
  or user-supplied coordinates.
- Durable SQLite WAL cache with >=3h per-region reservation before upstream dispatch and
  global >=1s traffic reservation.
- In-process singleflight coalescing so concurrent requests for the same region share a single
  upstream call instead of thundering-herd 503s or duplicate MET requests.
- Strict JSON parsing (no duplicate keys, no NaN/Infinity), bounded payload <= 2 MiB,
  strict TLS verification (no unverified HTTPS/HTTP downgrade), safe redirect allowlist.
- Conditional requests (If-Modified-Since) and 304 handling preserving original receivedAt
  and Last-Modified validator.
- Versioned response envelope (schemaVersion=2) with transparent sourceTime, receivedAt,
  expiresAt, freshness, sourceName, attribution, locationId, locationLabel, timezone, plus
  legacy aliases fetchedAt/validUntil for seamless migration.
- Read-only /v1/health endpoint returning non-sensitive service status only.
"""
from __future__ import annotations

import datetime as dt
import email.utils
import gzip
import io
import json
import math
import os
import pathlib
import re
import sqlite3
import ssl
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import zlib
from contextlib import contextmanager
from dataclasses import dataclass
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

SCHEMA_VERSION = 2
MS_HOUR = 3_600_000
MIN_INTERVAL = 3 * MS_HOUR
GLOBAL_MIN_INTERVAL_MS = 1_000
MAX_BYTES = 2 * 1024 * 1024
MAX_BACKOFF_MS = 24 * MS_HOUR
SINGLEFLIGHT_WAIT_S = 12.0

UA = "DALVETER/1.1.0 (https://github.com/turrope13/DALVETER)"
SOURCE_URL = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
SOURCE_NAME = "MET Norway Locationforecast 2.0"
ATTRIBUTION = (
    "MET Norway / CC BY 4.0 · https://api.met.no/ · "
    "https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза"
)

INVALID = {"error": "invalid_region_or_request", "schemaVersion": SCHEMA_VERSION}
UNAVAILABLE = {"error": "forecast_unavailable", "schemaVersion": SCHEMA_VERSION}
NOT_FOUND = {"error": "not_found", "schemaVersion": SCHEMA_VERSION}
REGION_RE = re.compile(r"RU-[A-Z]{2,3}\Z")
SYMBOL_RE = re.compile(r"[a-z0-9_]{1,48}\Z")


@dataclass(frozen=True)
class UpstreamResult:
    status: int
    expires: str | None
    modified: str | None
    body: bytes
    retry_after: str | None = None


def parse_request(target: str) -> tuple[str, str | None]:
    """Return (route, region_id) where route is 'weather', 'health', 'not_found', or 'invalid'."""
    if not target or len(target) > 160 or any(ord(c) < 32 or ord(c) > 126 for c in target):
        return "invalid", None
    try:
        p = urllib.parse.urlsplit(target)
    except ValueError:
        return "invalid", None
    if p.scheme or p.netloc or p.fragment:
        return "invalid", None
    if p.path == "/v1/health":
        return ("health", None) if not p.query else ("invalid", None)
    if p.path != "/v1/weather":
        return "not_found", None
    try:
        params = urllib.parse.parse_qsl(
            p.query, keep_blank_values=True, strict_parsing=True, max_num_fields=1
        )
    except ValueError:
        return "invalid", None
    if len(params) != 1:
        return "invalid", None
    key, value = params[0]
    if key == "regionId" and REGION_RE.fullmatch(value):
        return "weather", value
    return "invalid", None


def strict_json(data: bytes):
    def pairs(items):
        result = {}
        for key, value in items:
            if key in result:
                raise ValueError("duplicate key")
            result[key] = value
        return result

    def reject_constant(_value):
        raise ValueError("nonfinite JSON")

    def finite_float(value):
        parsed = float(value)
        if not math.isfinite(parsed):
            raise ValueError("nonfinite JSON number")
        return parsed

    try:
        document = json.loads(
            data.decode("utf-8", errors="strict"),
            object_pairs_hook=pairs,
            parse_constant=reject_constant,
            parse_float=finite_float,
        )
    except RecursionError as exc:
        raise ValueError("JSON nesting exceeds parser limit") from exc

    # MET GeoJSON uses shallow, fixed structures. Bound the depth even in ignored
    # extension fields, so the accepted document can be encoded safely for Android.
    stack = [(document, 0)]
    count = 0
    while stack:
        node, depth = stack.pop()
        count += 1
        # The Android reader accepts at most 32 levels and 100000 nodes,
        # including the additional gateway envelope.
        if depth > 30 or count > 99000:
            raise ValueError("JSON complexity exceeds forecast limit")
        if isinstance(node, dict):
            for key, value in node.items():
                key.encode("utf-8", errors="strict")
                stack.append((value, depth + 1))
        elif isinstance(node, list):
            stack.extend((value, depth + 1) for value in node)
        elif isinstance(node, str):
            node.encode("utf-8", errors="strict")
    return document


def http_date(value: str | None) -> int:
    if not value or len(value) > 80:
        raise ValueError("missing or oversized timestamp")
    x = email.utils.parsedate_to_datetime(value)
    if x.tzinfo is None:
        raise ValueError("missing timezone")
    return int(x.timestamp() * 1000)


def finite(value, low: float, high: float) -> bool:
    return type(value) in (float, int) and math.isfinite(value) and low <= value <= high


def _optional_metric(details: dict, units: dict, key: str, expected_unit: str, low: float, high: float):
    if key not in details or details[key] is None:
        return
    if units.get(key) != expected_unit:
        raise ValueError(f"unexpected unit for {key}")
    if not finite(details[key], low, high):
        raise ValueError(f"out of bounds {key}")


def validate_forecast(raw: bytes, center: dict, now: int) -> tuple[dict, int | None]:
    """Validate MET GeoJSON payload and return (document, source_updated_at_ms)."""
    if not 1 <= len(raw) <= MAX_BYTES:
        raise ValueError("forecast body out of bounds")
    obj = strict_json(raw)
    if not isinstance(obj, dict) or obj.get("type") != "Feature":
        raise ValueError("not a GeoJSON Feature")
    geom = obj.get("geometry")
    if not isinstance(geom, dict) or geom.get("type") != "Point":
        raise ValueError("not a Point geometry")
    coords = geom.get("coordinates")
    if (
        not isinstance(coords, list)
        or len(coords) not in (2, 3)
        or not finite(coords[0], -180, 180)
        or not finite(coords[1], -90, 90)
    ):
        raise ValueError("bad coordinates")
    if abs(coords[0] - float(center["lon"])) > 0.00011 or abs(coords[1] - float(center["lat"])) > 0.00011:
        raise ValueError("different center")

    props = obj.get("properties")
    if not isinstance(props, dict):
        raise ValueError("missing properties")
    meta = props.get("meta")
    if not isinstance(meta, dict):
        raise ValueError("missing meta")
    units = meta.get("units")
    if not isinstance(units, dict):
        raise ValueError("missing units")

    source_updated_ms: int | None = None
    updated_raw = meta.get("updated_at")
    if updated_raw is not None:
        if not isinstance(updated_raw, str) or len(updated_raw) > 40:
            raise ValueError("bad updated_at")
        ustamp = dt.datetime.fromisoformat(updated_raw.replace("Z", "+00:00"))
        if ustamp.tzinfo is None:
            raise ValueError("missing updated_at timezone")
        source_updated_ms = int(ustamp.timestamp() * 1000)
        if source_updated_ms <= 0 or source_updated_ms > now + 5 * 60_000:
            raise ValueError("implausible updated_at")

    required = {
        "air_temperature": ("celsius", -100, 65),
        "wind_speed": ("m/s", 0, 150),
        "air_pressure_at_sea_level": ("hPa", 800, 1150),
    }
    if any(units.get(k) != spec[0] for k, spec in required.items()):
        raise ValueError("unexpected units")

    rows = props.get("timeseries")
    if not isinstance(rows, list) or not 1 <= len(rows) <= 500:
        raise ValueError("bad forecast count")

    prior = None
    for row in rows:
        if not isinstance(row, dict) or not isinstance(row.get("time"), str) or len(row["time"]) > 40:
            raise ValueError("bad row time")
        stamp = dt.datetime.fromisoformat(row["time"].replace("Z", "+00:00"))
        if stamp.tzinfo is None:
            raise ValueError("missing forecast timezone")
        ms = int(stamp.timestamp() * 1000)
        if not now - 24 * MS_HOUR <= ms <= now + 240 * MS_HOUR or (prior is not None and ms <= prior):
            raise ValueError("bad forecast time/order")
        prior = ms

        data = row.get("data")
        if not isinstance(data, dict):
            raise ValueError("missing data")
        instant = data.get("instant")
        details = instant.get("details") if isinstance(instant, dict) else None
        if not isinstance(details, dict):
            raise ValueError("missing instant details")
        if any(not finite(details.get(k), spec[1], spec[2]) for k, spec in required.items()):
            raise ValueError("invalid required weather value")

        # Validate optional instant metrics if present (never synthesize missing)
        _optional_metric(details, units, "relative_humidity", "%", 0, 100)
        _optional_metric(details, units, "cloud_area_fraction", "%", 0, 100)
        _optional_metric(details, units, "wind_from_direction", "degrees", 0, 360)
        _optional_metric(details, units, "wind_speed_of_gust", "m/s", 0, 150)

        # Validate optional 1h and 6h blocks separately (never mix or divide)
        for interval_key in ("next_1_hours", "next_6_hours"):
            block = data.get(interval_key)
            if block is None:
                continue
            if not isinstance(block, dict):
                raise ValueError(f"invalid {interval_key}")
            b_details = block.get("details")
            if b_details is not None:
                if not isinstance(b_details, dict):
                    raise ValueError(f"invalid {interval_key}.details")
                _optional_metric(b_details, units, "precipitation_amount", "mm", 0, 1000)
                _optional_metric(b_details, units, "probability_of_precipitation", "%", 0, 100)
            b_summary = block.get("summary")
            if b_summary is not None:
                if not isinstance(b_summary, dict):
                    raise ValueError(f"invalid {interval_key}.summary")
                sym = b_summary.get("symbol_code")
                if sym is not None and (not isinstance(sym, str) or not SYMBOL_RE.fullmatch(sym)):
                    raise ValueError(f"invalid {interval_key}.symbol_code")

    return obj, source_updated_ms


class _InFlight:
    def __init__(self) -> None:
        self.event = threading.Event()
        self.result: tuple[int, dict] = (503, UNAVAILABLE)


class WeatherCache:
    def __init__(self, path, centers: dict, fetch, clock=lambda: int(time.time() * 1000)):
        self.path = str(path)
        self.centers = centers
        self.fetch = fetch
        self.clock = clock
        self._sf_lock = threading.Lock()
        self._inflight: dict[str, _InFlight] = {}
        with self._connect() as con:
            con.execute("PRAGMA journal_mode=WAL")
            con.executescript(
                """
                CREATE TABLE IF NOT EXISTS cache(
                    region TEXT PRIMARY KEY,
                    raw BLOB,
                    fetched INTEGER,
                    expires INTEGER,
                    modified TEXT,
                    source_time INTEGER,
                    next_allowed INTEGER NOT NULL DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS global_rate(
                    id INTEGER PRIMARY KEY CHECK(id=1),
                    last_reserved INTEGER NOT NULL,
                    blocked_until INTEGER NOT NULL
                );
                INSERT OR IGNORE INTO global_rate VALUES(1, 0, 0);
                """
            )
            # Safe additive migration if opening an older donor DB without source_time
            cols = {r[1] for r in con.execute("PRAGMA table_info(cache)").fetchall()}
            if "source_time" not in cols:
                con.execute("ALTER TABLE cache ADD COLUMN source_time INTEGER")

    @contextmanager
    def _connect(self):
        con = sqlite3.connect(self.path, timeout=3.0)
        try:
            con.execute("PRAGMA busy_timeout=3000")
            con.row_factory = sqlite3.Row
            with con:
                yield con
        finally:
            con.close()

    def health(self) -> tuple[int, dict]:
        now = self.clock()
        try:
            with self._connect() as con:
                row = con.execute(
                    "SELECT last_reserved, blocked_until FROM global_rate WHERE id=1"
                ).fetchone()
                total = con.execute(
                    "SELECT COUNT(*) FROM cache WHERE region GLOB 'RU-*' AND raw IS NOT NULL"
                ).fetchone()[0]
                fresh = con.execute(
                    "SELECT COUNT(*) FROM cache WHERE region GLOB 'RU-*' AND raw IS NOT NULL AND fetched <= ? AND expires > ?",
                    (now, now),
                ).fetchone()[0]
            return 200, {
                "schemaVersion": SCHEMA_VERSION,
                "status": "ok",
                "provider": SOURCE_NAME,
                "centersCount": len(self.centers),
                "cachedRegions": total,
                "freshRegions": fresh,
                "upstreamBlocked": bool(row and now < row["blocked_until"]),
            }
        except sqlite3.Error:
            return 503, {"schemaVersion": SCHEMA_VERSION, "status": "degraded"}

    def _envelope(self, row, region: str, now: int) -> dict | None:
        if not row or row["raw"] is None or row["fetched"] is None or row["expires"] is None:
            return None
        if not row["fetched"] <= now < row["expires"] or now - row["fetched"] > 24 * MS_HOUR:
            return None
        try:
            document, parsed_source_time = validate_forecast(row["raw"], self.centers[region], now)
        except (ValueError, KeyError, TypeError, OverflowError):
            return None
        center = self.centers[region]
        source_time = row["source_time"] if row["source_time"] is not None else parsed_source_time
        return {
            "schemaVersion": SCHEMA_VERSION,
            "regionId": region,
            "locationId": f"met_region_{region}",
            "locationLabel": center.get("label", region),
            "timezone": center.get("tz"),
            "sourceName": SOURCE_NAME,
            "attribution": ATTRIBUTION,
            "sourceTime": source_time,
            "receivedAt": row["fetched"],
            "expiresAt": row["expires"],
            "fetchedAt": row["fetched"],
            "validUntil": row["expires"],
            "freshness": "CURRENT",
            "forecast": document,
        }

    def get(self, region: str) -> tuple[int, dict]:
        if region not in self.centers:
            return 400, INVALID

        # Fast-path: check singleflight or fresh cache
        follower: _InFlight | None = None
        leader: _InFlight | None = None
        with self._sf_lock:
            existing = self._inflight.get(region)
            if existing is not None:
                follower = existing
            else:
                leader = _InFlight()
                self._inflight[region] = leader

        if follower is not None:
            if follower.event.wait(timeout=SINGLEFLIGHT_WAIT_S):
                return follower.result
            return 503, UNAVAILABLE

        assert leader is not None
        try:
            result = self._get_leader(region)
            leader.result = result
            return result
        finally:
            with self._sf_lock:
                self._inflight.pop(region, None)
            leader.event.set()

    def _admit_reservation(self, con, region: str, row, now: int) -> bool:
        """Fixed city allowlist needs no extra quota; optional cell lab may bound rows here."""
        return True

    def _get_leader(self, region: str) -> tuple[int, dict]:
        now = self.clock()
        try:
            with self._connect() as con:
                con.execute("BEGIN IMMEDIATE")
                row = con.execute("SELECT * FROM cache WHERE region=?", (region,)).fetchone()
                cached = self._envelope(row, region, now)
                if cached is not None:
                    return 200, cached
                last, blocked = con.execute(
                    "SELECT last_reserved, blocked_until FROM global_rate WHERE id=1"
                ).fetchone()
                if now < max(last + GLOBAL_MIN_INTERVAL_MS, blocked, row["next_allowed"] if row else 0):
                    return 503, UNAVAILABLE
                if not self._admit_reservation(con, region, row, now):
                    return 503, UNAVAILABLE
                reservation = now + MIN_INTERVAL
                con.execute(
                    "INSERT INTO cache(region, next_allowed) VALUES(?, ?) "
                    "ON CONFLICT(region) DO UPDATE SET next_allowed=excluded.next_allowed",
                    (region, reservation),
                )
                con.execute("UPDATE global_rate SET last_reserved=? WHERE id=1", (now,))
            # Reservation is durable before dispatch; no blind retry on crash or exception.
            modified = row["modified"] if row and row["raw"] is not None else None
            try:
                reply = self.fetch(region, self.centers[region], modified)
            except Exception:
                return 503, UNAVAILABLE

            received = self.clock()
            # A backward clock jump cannot create a new valid receipt.
            if received < now:
                return 503, UNAVAILABLE
            if reply.status in (429, 503):
                delay = MS_HOUR if reply.status == 429 else 5 * 60_000
                try:
                    if reply.retry_after and reply.retry_after.isdigit():
                        retry = int(reply.retry_after) * 1000
                    else:
                        retry = http_date(reply.retry_after) - received
                    delay = min(MAX_BACKOFF_MS, max(delay, retry))
                except (ValueError, TypeError, OverflowError):
                    pass
                with self._connect() as con:
                    con.execute(
                        "UPDATE global_rate SET blocked_until=max(blocked_until, ?) WHERE id=1",
                        (received + delay,),
                    )
                return 503, UNAVAILABLE

            if reply.status not in (200, 304):
                return 503, UNAVAILABLE

            try:
                expires = http_date(reply.expires)
                if not received < expires <= received + 24 * MS_HOUR:
                    raise ValueError("invalid expiry")
                if reply.status == 304:
                    if not row or row["raw"] is None or not modified or reply.body:
                        raise ValueError("304 without known cache")
                    raw = row["raw"]
                    fetched = row["fetched"]
                    source_time = row["source_time"]
                else:
                    if http_date(reply.modified) > received:
                        raise ValueError("invalid last modified")
                    raw = reply.body
                    fetched = received
                    modified = reply.modified
                    _, source_time = validate_forecast(raw, self.centers[region], received)
                validate_forecast(raw, self.centers[region], received)
            except (ValueError, KeyError, TypeError, OverflowError):
                return 503, UNAVAILABLE

            with self._connect() as con:
                con.execute(
                    "UPDATE cache SET raw=?, fetched=?, expires=?, modified=?, source_time=?, next_allowed=? "
                    "WHERE region=? AND next_allowed=?",
                    (raw, fetched, expires, modified, source_time, max(reservation, expires), region, reservation),
                )
                updated_row = con.execute("SELECT * FROM cache WHERE region=?", (region,)).fetchone()
            result = self._envelope(updated_row, region, received)
            return (200, result) if result is not None else (503, UNAVAILABLE)
        except (sqlite3.Error, OverflowError):
            return 503, UNAVAILABLE


class SafeRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        p = urllib.parse.urlsplit(newurl)
        if p.scheme != "https" or p.hostname != "api.met.no" or p.username or p.password or p.port not in (None, 443):
            raise urllib.error.HTTPError(newurl, code, "unsafe redirect", headers, fp)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def met_fetch(_region: str, center: dict, modified: str | None) -> UpstreamResult:
    """Only the allowlisted public center is sent. Never forward client IP, GPS, or headers."""
    url = SOURCE_URL + "?" + urllib.parse.urlencode({"lat": center["lat"], "lon": center["lon"]})
    headers = {"User-Agent": UA, "Accept": "application/json", "Accept-Encoding": "gzip, deflate"}
    if modified:
        headers["If-Modified-Since"] = modified
    opener = urllib.request.build_opener(
        SafeRedirect, urllib.request.HTTPSHandler(context=ssl.create_default_context())
    )
    try:
        with opener.open(urllib.request.Request(url, headers=headers), timeout=15) as res:
            status, h = res.status, res.headers
            if status != 200:
                return UpstreamResult(status, h.get("Expires"), h.get("Last-Modified"), b"", h.get("Retry-After"))
            if h.get_content_type() not in ("application/json", "application/geo+json"):
                raise ValueError("bad content type")
            raw = res.read(MAX_BYTES + 1)
            if len(raw) > MAX_BYTES:
                raise ValueError("compressed data too large")
            enc = (h.get("Content-Encoding") or "identity").lower()
            if enc == "gzip":
                with gzip.GzipFile(fileobj=io.BytesIO(raw)) as gz:
                    raw = gz.read(MAX_BYTES + 1)
                if len(raw) > MAX_BYTES:
                    raise ValueError("decompressed gzip too large")
            elif enc == "deflate":
                d = zlib.decompressobj()
                raw = d.decompress(raw, MAX_BYTES + 1)
                if len(raw) > MAX_BYTES or not d.eof:
                    raise ValueError("truncated or oversized deflate")
            elif enc != "identity":
                raise ValueError("bad encoding")
            return UpstreamResult(status, h.get("Expires"), h.get("Last-Modified"), raw)
    except urllib.error.HTTPError as e:
        return UpstreamResult(
            e.code, e.headers.get("Expires"), e.headers.get("Last-Modified"), b"", e.headers.get("Retry-After")
        )


def handler_factory(cache: WeatherCache):
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, *args):
            # Privacy: never log client IPs, User-Agents, or query strings.
            pass

        def _write_json(self, status: int, payload: dict):
            raw = json.dumps(payload, ensure_ascii=False, separators=(",", ":"), allow_nan=False).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(raw)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Connection", "close")
            self.end_headers()
            self.wfile.write(raw)

        def do_GET(self):
            route, region = parse_request(self.path)
            if route == "health":
                status, payload = cache.health()
            elif route == "weather" and region is not None:
                status, payload = cache.get(region)
            elif route == "not_found":
                status, payload = 404, NOT_FOUND
            else:
                status, payload = 400, INVALID
            self._write_json(status, payload)

        def do_POST(self):
            self._write_json(405, {"error": "method_not_allowed", "schemaVersion": SCHEMA_VERSION})

    return Handler


def main():
    if os.environ.get("DALVETER_MET_OWNER_ACCEPTED") != "1":
        raise SystemExit("MET disabled: operator acceptance and explicit local configuration required")
    cache_path = os.environ.get("DALVETER_MET_CACHE_PATH")
    if not cache_path:
        raise SystemExit("Persistent cache path required")
    port = int(os.environ.get("DALVETER_MET_PORT", "8769"))
    if not 1024 <= port <= 65535:
        raise SystemExit("Invalid loopback port")
    with pathlib.Path(__file__).with_name("centers.json").open(encoding="utf-8") as f:
        centers = json.load(f)
    if len(centers) != 83 or any(not REGION_RE.fullmatch(k) for k in centers):
        raise SystemExit("Unexpected region directory")
    server = ThreadingHTTPServer(("127.0.0.1", port), handler_factory(WeatherCache(cache_path, centers, met_fetch)))
    print(f"Loopback-only weather gateway listening on 127.0.0.1:{port}; not a public deployment.")
    server.serve_forever()


if __name__ == "__main__":
    main()
