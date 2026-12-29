import datetime as dt
import email.utils
import json
import pathlib
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

from weather_cache import (
    SCHEMA_VERSION,
    UpstreamResult,
    WeatherCache,
    handler_factory,
    parse_request,
    validate_forecast,
)

NOW = 1798538400000  # 2026-12-29T10:00:00Z
HOUR = 3_600_000
DELAY = 3 * HOUR
CENTER = {
    "RU-MOW": {"label": "Москва", "lat": "55.7541", "lon": "37.6135", "tz": "Europe/Moscow"},
    "RU-TA": {"label": "Казань", "lat": "55.7518", "lon": "49.1243", "tz": "Europe/Moscow"},
    "RU-PRI": {"label": "Владивосток", "lat": "43.1300", "lon": "131.9100", "tz": "Asia/Vladivostok"},
}


def http_dt(ms: int) -> str:
    return email.utils.format_datetime(dt.datetime.fromtimestamp(ms / 1000, dt.timezone.utc), usegmt=True)


def make_forecast(center: dict, timestamp: int = NOW, precip_6h: float | None = 1.25, symbol: str | None = "cloudy") -> bytes:
    units = {
        "air_temperature": "celsius",
        "wind_speed": "m/s",
        "air_pressure_at_sea_level": "hPa",
        "relative_humidity": "%",
        "cloud_area_fraction": "%",
        "wind_from_direction": "degrees",
        "precipitation_amount": "mm",
    }
    row_data = {
        "instant": {
            "details": {
                "air_temperature": -4.2,
                "wind_speed": 3.0,
                "air_pressure_at_sea_level": 1010.0,
                "relative_humidity": 78,
                "cloud_area_fraction": 85,
                "wind_from_direction": 215,
            }
        }
    }
    if precip_6h is not None:
        row_data["next_6_hours"] = {
            "summary": {"symbol_code": symbol} if symbol else {},
            "details": {"precipitation_amount": precip_6h},
        }
    return json.dumps(
        {
            "type": "Feature",
            "geometry": {"type": "Point", "coordinates": [float(center["lon"]), float(center["lat"])]},
            "properties": {
                "meta": {
                    "updated_at": dt.datetime.fromtimestamp((timestamp - 600_000) / 1000, dt.timezone.utc)
                    .isoformat()
                    .replace("+00:00", "Z"),
                    "units": units,
                },
                "timeseries": [
                    {
                        "time": dt.datetime.fromtimestamp(timestamp / 1000, dt.timezone.utc)
                        .isoformat()
                        .replace("+00:00", "Z"),
                        "data": row_data,
                    }
                ],
            },
        }
    ).encode("utf-8")


class Clock:
    def __init__(self):
        self.now = NOW

    def __call__(self):
        return self.now


class WeatherGatewayTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = pathlib.Path(self.temp.name) / "test.sqlite3"
        self.clock = Clock()
        self.calls = []
        self.responses = []
        self.fetch_hook = None
        self.cache = WeatherCache(self.db, CENTER, self.fetch, self.clock)

    def tearDown(self):
        self.temp.cleanup()

    def fetch(self, region, center, modified):
        self.calls.append((region, modified))
        if self.fetch_hook is not None:
            return self.fetch_hook(region, center, modified)
        return self.responses.pop(0)

    def ok(self, region="RU-MOW", expires=None):
        return UpstreamResult(
            200,
            http_dt(expires or self.clock.now + HOUR),
            http_dt(self.clock.now - 60_000),
            make_forecast(CENTER[region], self.clock.now),
        )

    def test_01_centers_json_has_83_regions_and_valid_timezones(self):
        centers = json.loads(pathlib.Path(__file__).with_name("centers.json").read_text(encoding="utf-8"))
        self.assertEqual(len(centers), 83)
        for code, entry in centers.items():
            self.assertTrue(code.startswith("RU-"))
            self.assertIn("tz", entry)
            self.assertTrue(entry["tz"].startswith(("Europe/", "Asia/")))

    def test_02_strict_route_and_allowlist(self):
        self.assertEqual(parse_request("/v1/weather?regionId=RU-MOW"), ("weather", "RU-MOW"))
        self.assertEqual(parse_request("/v1/health"), ("health", None))
        for bad in [
            "/v1/weather?regionId=RU-MOW&regionId=RU-TA",
            "/v1/weather?lat=55.75&lon=37.61",
            "/v1/weather?regionId=RU-MOW&url=https://example.com",
            "/v1/weather?regionId=",
            "/v1/health?foo=bar",
            "https://api.met.no/v1/weather?regionId=RU-MOW",
        ]:
            self.assertEqual(parse_request(bad)[0], "invalid", bad)
        self.assertEqual(parse_request("/v1/unknown")[0], "not_found")
        self.assertEqual(self.cache.get("APP-CRIMEA")[0], 400)
        self.assertEqual(self.calls, [])

    def test_03_cache_and_3h_reservation_persist_across_restart(self):
        self.responses.append(self.ok())
        status, payload = self.cache.get("RU-MOW")
        self.assertEqual(status, 200)
        self.assertEqual(payload["schemaVersion"], SCHEMA_VERSION)
        self.assertEqual(payload["regionId"], "RU-MOW")
        self.assertEqual(payload["locationId"], "met_region_RU-MOW")
        self.assertEqual(payload["locationLabel"], "Москва")
        self.assertEqual(payload["timezone"], "Europe/Moscow")
        self.assertEqual(payload["receivedAt"], NOW)
        self.assertEqual(payload["fetchedAt"], NOW)
        self.assertEqual(payload["freshness"], "CURRENT")
        self.assertIsNotNone(payload["sourceTime"])
        # Second call inside TTL serves cache without upstream hit
        self.assertEqual(self.cache.get("RU-MOW")[0], 200)
        self.assertEqual(len(self.calls), 1)
        # Advance past 1h expiry but inside 3h reservation and reopen DB
        self.clock.now += HOUR + 1000
        self.cache = WeatherCache(self.db, CENTER, self.fetch, self.clock)
        self.assertEqual(self.cache.get("RU-MOW")[0], 503)
        self.assertEqual(len(self.calls), 1)

    def test_04_304_preserves_original_received_at_and_validator(self):
        self.responses.append(self.ok())
        self.assertEqual(self.cache.get("RU-MOW")[0], 200)
        self.clock.now += DELAY + 1000
        self.responses.append(UpstreamResult(304, http_dt(self.clock.now + HOUR), None, b""))
        status, payload = self.cache.get("RU-MOW")
        self.assertEqual(status, 200)
        self.assertEqual(payload["receivedAt"], NOW)
        self.assertEqual(payload["expiresAt"], self.clock.now + HOUR)
        self.assertEqual(self.calls[-1], ("RU-MOW", http_dt(NOW - 60_000)))

    def test_05_mismatched_center_rejected_and_no_retry(self):
        self.responses.append(self.ok("RU-TA"))
        self.assertEqual(self.cache.get("RU-MOW")[0], 503)
        self.assertEqual(self.cache.get("RU-MOW")[0], 503)
        self.assertEqual(len(self.calls), 1)

    def test_06_429_retry_after_blocks_globally(self):
        self.responses.append(UpstreamResult(429, None, None, b"", retry_after="3600"))
        self.assertEqual(self.cache.get("RU-MOW")[0], 503)
        self.assertEqual(self.cache.get("RU-TA")[0], 503)
        self.assertEqual(len(self.calls), 1)

    def test_07_503_retry_after_http_date_persists(self):
        retry_target = self.clock.now + 900_000
        self.responses.append(UpstreamResult(503, None, None, b"", retry_after=http_dt(retry_target)))
        self.assertEqual(self.cache.get("RU-MOW")[0], 503)
        self.cache = WeatherCache(self.db, CENTER, self.fetch, self.clock)
        self.assertEqual(self.cache.get("RU-TA")[0], 503)
        self.assertEqual(len(self.calls), 1)

    def test_08_global_1s_rate_reservation(self):
        self.responses.append(self.ok("RU-MOW"))
        self.assertEqual(self.cache.get("RU-MOW")[0], 200)
        self.assertEqual(self.cache.get("RU-TA")[0], 503)
        self.clock.now += 1000
        self.responses.append(self.ok("RU-TA"))
        self.assertEqual(self.cache.get("RU-TA")[0], 200)
        self.assertEqual(len(self.calls), 2)

    def test_09_singleflight_coalesces_concurrent_identical_requests(self):
        gate = threading.Event()
        entered = threading.Event()

        def slow_fetch(region, center, modified):
            entered.set()
            gate.wait(timeout=3.0)
            return self.ok(region)

        self.fetch_hook = slow_fetch
        results = []

        def worker():
            results.append(self.cache.get("RU-MOW"))

        t1 = threading.Thread(target=worker)
        t2 = threading.Thread(target=worker)
        t3 = threading.Thread(target=worker)
        t1.start()
        self.assertTrue(entered.wait(timeout=2.0))
        t2.start()
        t3.start()
        time.sleep(0.05)
        gate.set()
        for t in (t1, t2, t3):
            t.join(timeout=3.0)
        self.assertEqual(len(results), 3)
        self.assertTrue(all(s == 200 and p["regionId"] == "RU-MOW" for s, p in results))
        self.assertEqual(len(self.calls), 1)

    def test_10_rejects_duplicate_json_keys_nan_and_oversized_payload(self):
        raw = make_forecast(CENTER["RU-MOW"], NOW).decode("utf-8")
        dup = raw.replace('"type": "Feature"', '"type": "Feature", "type": "Feature"', 1).encode("utf-8")
        with self.assertRaises(ValueError):
            validate_forecast(dup, CENTER["RU-MOW"], NOW)
        nan_body = raw.replace("-4.2", "NaN").encode("utf-8")
        with self.assertRaises(ValueError):
            validate_forecast(nan_body, CENTER["RU-MOW"], NOW)
        with self.assertRaises(ValueError):
            validate_forecast(b"x" * (2 * 1024 * 1024 + 1), CENTER["RU-MOW"], NOW)

    def test_11_six_hour_precip_and_symbol_validated_without_synthesizing_hourly(self):
        raw = make_forecast(CENTER["RU-MOW"], NOW, precip_6h=2.5, symbol="lightrain")
        doc, src_time = validate_forecast(raw, CENTER["RU-MOW"], NOW)
        self.assertIsNotNone(src_time)
        row = doc["properties"]["timeseries"][0]["data"]
        self.assertNotIn("next_1_hours", row)
        self.assertEqual(row["next_6_hours"]["details"]["precipitation_amount"], 2.5)
        bad_sym = make_forecast(CENTER["RU-MOW"], NOW, precip_6h=1.0, symbol="bad symbol!@#")
        with self.assertRaises(ValueError):
            validate_forecast(bad_sym, CENTER["RU-MOW"], NOW)

    def test_12_health_endpoint_and_loopback_http_security(self):
        self.responses.append(self.ok("RU-PRI"))
        server = ThreadingHTTPServer(("127.0.0.1", 0), handler_factory(self.cache))
        worker = threading.Thread(target=server.serve_forever, daemon=True)
        worker.start()
        base = f"http://127.0.0.1:{server.server_port}"
        try:
            with urllib.request.urlopen(base + "/v1/health", timeout=3) as res:
                self.assertEqual(res.status, 200)
                h = json.load(res)
                self.assertEqual(h["status"], "ok")
                self.assertEqual(h["schemaVersion"], SCHEMA_VERSION)
                self.assertEqual(h["centersCount"], 3)
            with self.assertRaises(urllib.error.HTTPError) as bad_q:
                urllib.request.urlopen(base + "/v1/weather?lat=43.13&lon=131.91", timeout=3)
            self.assertEqual(bad_q.exception.code, 400)
            with self.assertRaises(urllib.error.HTTPError) as not_found:
                urllib.request.urlopen(base + "/v1/other", timeout=3)
            self.assertEqual(not_found.exception.code, 404)
            with urllib.request.urlopen(base + "/v1/weather?regionId=RU-PRI", timeout=3) as res:
                self.assertEqual(res.status, 200)
                self.assertEqual(res.headers.get("Cache-Control"), "no-store")
                self.assertEqual(res.headers.get("X-Content-Type-Options"), "nosniff")
                payload = json.load(res)
                self.assertEqual(payload["regionId"], "RU-PRI")
                self.assertEqual(payload["timezone"], "Asia/Vladivostok")
                self.assertEqual(payload["locationLabel"], "Владивосток")
        finally:
            server.shutdown()
            server.server_close()
            worker.join(timeout=3)


if __name__ == "__main__":
    unittest.main()
