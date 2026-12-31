"""Region-only DALVETER MET weather service, durable PostgreSQL reservations.

No arbitrary upstream URL, user coordinates, client headers or IP logging.
Production use requires owner acceptance and a separately verified HTTPS host.
The original SQLite gateway and GPS laboratory are unchanged.
"""
from __future__ import annotations

import json
import os
import pathlib
import socket
import threading
import time
from http.server import ThreadingHTTPServer

import psycopg
from psycopg.rows import dict_row

from weather_cache import (
    WeatherCache, REGION_RE, SCHEMA_VERSION, SOURCE_NAME, MS_HOUR,
    MIN_INTERVAL, GLOBAL_MIN_INTERVAL_MS, MAX_BACKOFF_MS, INVALID, UNAVAILABLE,
    MAX_BYTES, validate_forecast, http_date, met_fetch, handler_factory,
)

SAFE_CENTERS_COUNT = 83

class PostgresWeatherCache(WeatherCache):
    """Reuse the reviewed region envelope and in-process coalescing.

    A row lock on the singleton global rate row serializes reservations across
    containers/restarts; HTTP I/O only happens after COMMIT. No automatic retry.
    Postgres is fail-closed and all timestamps are BIGINT epoch milliseconds.
    """
    def __init__(self, dsn, centers, fetch, clock=lambda:int(time.time()*1000)):
        if not isinstance(dsn,str) or not dsn.strip():
            raise ValueError("Persistent PostgreSQL configuration required")
        self.dsn=dsn
        self.centers=centers
        self.fetch=fetch
        self.clock=clock
        self._sf_lock=threading.Lock()
        self._inflight={}
        with self._connect() as con:
            con.execute("""CREATE TABLE IF NOT EXISTS dalveter_weather_cache (
                region TEXT PRIMARY KEY, raw BYTEA, fetched BIGINT, expires BIGINT,
                modified TEXT, source_time BIGINT, next_allowed BIGINT NOT NULL DEFAULT 0,
                CHECK (raw IS NULL OR octet_length(raw) <= 2097152)
            )""")
            con.execute("""CREATE TABLE IF NOT EXISTS dalveter_weather_global (
                id SMALLINT PRIMARY KEY CHECK(id=1), last_reserved BIGINT NOT NULL,
                blocked_until BIGINT NOT NULL
            )""")
            con.execute("INSERT INTO dalveter_weather_global VALUES (1,0,0) ON CONFLICT(id) DO NOTHING")

    def _connect(self):
        # Four server workers, no connection pool, connection closes after
        # scope. Lock and query waits bounded; credentials never logged.
        return psycopg.connect(self.dsn, connect_timeout=3,
            options="-c statement_timeout=5000 -c lock_timeout=3000",
            row_factory=dict_row)

    def health(self):
        now=self.clock()
        try:
            with self._connect() as con:
                row=con.execute("SELECT blocked_until FROM dalveter_weather_global WHERE id=1").fetchone()
                counts=con.execute("""SELECT count(*) FILTER(WHERE raw IS NOT NULL) AS total,
                   count(*) FILTER(WHERE raw IS NOT NULL AND fetched<=%s AND expires>%s) AS fresh
                   FROM dalveter_weather_cache""",(now,now)).fetchone()
            return 200,{"schemaVersion":SCHEMA_VERSION,"status":"ok","provider":SOURCE_NAME,
                "centersCount":len(self.centers),"cachedRegions":counts["total"],
                "freshRegions":counts["fresh"],"upstreamBlocked":bool(row and now<row["blocked_until"])}
        except psycopg.Error:
            return 503,{"schemaVersion":SCHEMA_VERSION,"status":"degraded"}

    def _get_leader(self, region):
        now=self.clock()
        try:
            with self._connect() as con:
                # Lock global first, then inspect region after lock. READ COMMITTED
                # sees any committed reservation from another process.
                g=con.execute("SELECT last_reserved,blocked_until FROM dalveter_weather_global WHERE id=1 FOR UPDATE").fetchone()
                if not g:return 503,UNAVAILABLE
                row=con.execute("SELECT * FROM dalveter_weather_cache WHERE region=%s",(region,)).fetchone()
                cached=self._envelope(row,region,now)
                if cached is not None:return 200,cached
                if now<max(g["last_reserved"]+GLOBAL_MIN_INTERVAL_MS,g["blocked_until"],row["next_allowed"] if row else 0):
                    return 503,UNAVAILABLE
                reservation=now+MIN_INTERVAL
                con.execute("""INSERT INTO dalveter_weather_cache(region,next_allowed) VALUES(%s,%s)
                  ON CONFLICT(region) DO UPDATE SET next_allowed=EXCLUDED.next_allowed""",(region,reservation))
                con.execute("UPDATE dalveter_weather_global SET last_reserved=%s WHERE id=1",(now,))
            # Transaction has committed before upstream call, even if it fails.
            modified=row["modified"] if row and row["raw"] is not None else None
            try:
                reply=self.fetch(region,self.centers[region],modified)
            except Exception:
                return 503,UNAVAILABLE
            received=self.clock()
            if received<now:return 503,UNAVAILABLE
            if reply.status in (429,503):
                delay=MS_HOUR if reply.status==429 else 5*60_000
                try:
                    retry=int(reply.retry_after)*1000 if reply.retry_after and reply.retry_after.isdigit() else http_date(reply.retry_after)-received
                    delay=min(MAX_BACKOFF_MS,max(delay,retry))
                except (ValueError,TypeError,OverflowError):
                    pass
                with self._connect() as con:
                    con.execute("UPDATE dalveter_weather_global SET blocked_until=GREATEST(blocked_until,%s) WHERE id=1",(received+delay,))
                return 503,UNAVAILABLE
            if reply.status not in (200,304):return 503,UNAVAILABLE
            try:
                expires=http_date(reply.expires)
                if not received<expires<=received+24*MS_HOUR:raise ValueError("invalid expiry")
                if reply.status==304:
                    if not row or row["raw"] is None or not modified or reply.body:raise ValueError("bad revalidation")
                    raw=bytes(row["raw"]);fetched=row["fetched"];source_time=row["source_time"]
                else:
                    if http_date(reply.modified)>received:raise ValueError("future Last-Modified")
                    raw=reply.body;fetched=received;modified=reply.modified
                    _,source_time=validate_forecast(raw,self.centers[region],received)
                validate_forecast(raw,self.centers[region],received)
            except (ValueError,KeyError,TypeError,OverflowError):
                return 503,UNAVAILABLE
            with self._connect() as con:
                # Stale flight cannot overwrite a later reservation/record.
                con.execute("""UPDATE dalveter_weather_cache SET raw=%s,fetched=%s,expires=%s,
                    modified=%s,source_time=%s,next_allowed=%s WHERE region=%s AND next_allowed=%s""",
                    (raw,fetched,expires,modified,source_time,max(reservation,expires),region,reservation))
                updated=con.execute("SELECT * FROM dalveter_weather_cache WHERE region=%s",(region,)).fetchone()
            outgoing=self._envelope(updated,region,received)
            return (200,outgoing) if outgoing is not None else (503,UNAVAILABLE)
        except (psycopg.Error,OverflowError):
            return 503,UNAVAILABLE

class BoundedHTTPServer(ThreadingHTTPServer):
    daemon_threads=True
    request_queue_size=16
    def __init__(self,address,handler,workers=4):
        self._slots=threading.BoundedSemaphore(workers)
        super().__init__(address,handler)
    def process_request(self,request,address):
        if not self._slots.acquire(blocking=False):
            # No extra threads: overload is a short 503, not queued upstream I/O.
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
    if len(centers)!=SAFE_CENTERS_COUNT or any(not REGION_RE.fullmatch(r) for r in centers):
        raise SystemExit("Unexpected fixed regional directory")
    return centers

def main():
    if os.environ.get("DALVETER_MET_OWNER_ACCEPTED")!="1" or os.environ.get("DALVETER_WEATHER_DEPLOY_REGION_ONLY")!="1":
        raise SystemExit("Weather owner acceptance and explicit region-only enable are required")
    dsn=os.environ.get("DATABASE_URL","")
    if not dsn:raise SystemExit("Durable DATABASE_URL required")
    try:
        port=int(os.environ.get("PORT","8080"))
        if not 1024<=port<=65535:raise ValueError("port")
        cache=PostgresWeatherCache(dsn,load_centers(),met_fetch)
    except (ValueError,psycopg.Error):
        # Do not let exceptions expose a connection string or credentials.
        raise SystemExit("Weather database or port unavailable") from None
    # Binding in a container only after explicit configuration; the hosting
    # platform must terminate HTTPS. No TLS claim is made by this process.
    server=BoundedHTTPServer(("0.0.0.0",port),handler_factory(cache))
    print("Region-only DALVETER weather API ready behind verified HTTPS host",flush=True)
    server.serve_forever()

if __name__=="__main__":
    main()
