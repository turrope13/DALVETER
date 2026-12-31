"""Region-only durable SQLite gateway for a single PC (loopback only).
Uses the existing strict route, public fixed-city allowlist, persistent rate
reservations, TLS MET fetch and envelope validation. No GPS, API proxying
of arbitrary input, background refresh or exposed listening socket.
"""
import json
import os
import pathlib
import sqlite3
import threading
from http.server import ThreadingHTTPServer
from weather_cache import (WeatherCache, UNAVAILABLE, SCHEMA_VERSION, SOURCE_NAME,
                           ATTRIBUTION, MS_HOUR, REGION_RE, validate_forecast,
                           handler_factory, met_fetch)


class RegionSqliteCache(WeatherCache):
    def _historical_envelope(self, row, region, now):
        if not row or row["raw"] is None or row["fetched"] is None or row["expires"] is None:
            return None
        fetched,expires=row["fetched"],row["expires"]
        if not isinstance(fetched,int) or not isinstance(expires,int) or not 0<fetched<expires<=now or now-fetched>24*MS_HOUR:
            return None
        try:
            document,parsed_source_time=validate_forecast(bytes(row["raw"]),self.centers[region],now)
        except (ValueError,KeyError,TypeError,OverflowError):
            return None
        center=self.centers[region]
        return {"schemaVersion":SCHEMA_VERSION,"regionId":region,
            "locationId":f"met_region_{region}","locationLabel":center["label"],
            "timezone":center["tz"],"sourceName":SOURCE_NAME,"attribution":ATTRIBUTION,
            "sourceTime":row["source_time"] if row["source_time"] is not None else parsed_source_time,
            "receivedAt":fetched,"expiresAt":expires,"fetchedAt":fetched,"validUntil":expires,
            "freshness":"STALE","forecast":document}

    def _get_leader(self, region):
        # Base class owns all upstream reservations/retries. This branch is a
        # read-only fallback; never makes another source call or extends expiry.
        status,payload=super()._get_leader(region)
        if status != 503:
            return status,payload
        try:
            now=self.clock()
            with self._connect() as con:
                row=con.execute("SELECT * FROM cache WHERE region=?",(region,)).fetchone()
            # Another process may have just validly refreshed the row.
            fresh=self._envelope(row,region,now)
            if fresh is not None:
                return 200,fresh
            historical=self._historical_envelope(row,region,now)
            return (200,historical) if historical is not None else (503,UNAVAILABLE)
        except (sqlite3.Error,OverflowError,TypeError,KeyError):
            return 503,UNAVAILABLE


class BoundedHTTPServer(ThreadingHTTPServer):
    daemon_threads=True
    request_queue_size=16
    def __init__(self,address,handler,workers=4):
        self._slots=threading.BoundedSemaphore(workers)
        super().__init__(address,handler)
    def process_request(self,request,address):
        if not self._slots.acquire(blocking=False):
            try:
                request.settimeout(1)
                request.sendall(b"HTTP/1.1 503 Service Unavailable\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}")
            except OSError:
                pass
            finally:self.shutdown_request(request)
            return
        try:
            request.settimeout(8)
            super().process_request(request,address)
        except BaseException:
            self._slots.release()
            raise
    def process_request_thread(self,request,address):
        try: super().process_request_thread(request,address)
        finally:self._slots.release()


def load_centers():
    centers=json.loads(pathlib.Path(__file__).with_name("centers.json").read_text(encoding="utf-8"))
    if len(centers)!=83 or any(not REGION_RE.fullmatch(r) for r in centers):
        raise SystemExit("Unexpected fixed regional directory")
    return centers


def main():
    if os.environ.get("DALVETER_MET_OWNER_ACCEPTED")!="1" or os.environ.get("DALVETER_WEATHER_DEPLOY_REGION_ONLY")!="1":
        raise SystemExit("Weather owner acceptance and explicit region-only enable are required")
    db=os.environ.get("DALVETER_MET_CACHE_PATH","")
    if not db: raise SystemExit("Persistent cache file required")
    port=int(os.environ.get("DALVETER_MET_PORT","8769"))
    if not 1024<=port<=65535: raise SystemExit("Invalid loopback port")
    cache=RegionSqliteCache(db,load_centers(),met_fetch)
    server=BoundedHTTPServer(("127.0.0.1",port),handler_factory(cache))
    print("Region-only DALVETER SQLite gateway on loopback; no public TLS endpoint",flush=True)
    server.serve_forever()

if __name__=="__main__":
    main()
