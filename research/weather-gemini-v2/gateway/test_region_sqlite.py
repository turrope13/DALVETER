import pathlib
import sqlite3
import tempfile
import unittest
from contextlib import closing
from region_sqlite import RegionSqliteCache
from test_weather_cache import CENTER, Clock, NOW, HOUR, http_dt, make_forecast
from weather_cache import UpstreamResult

class RegionHistoryTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.path=pathlib.Path(self.temp.name)/'weather.sqlite'
        self.clock=Clock()
        self.calls=[]
        self.fail=False
        self.cache=RegionSqliteCache(self.path,CENTER,self.fetch,self.clock)
    def tearDown(self): self.temp.cleanup()
    def fetch(self,region,center,modified):
        self.calls.append((region,modified))
        if self.fail: raise OSError('fixture offline')
        return UpstreamResult(200,http_dt(self.clock.now+HOUR),http_dt(self.clock.now-60_000),make_forecast(center,self.clock.now))
    def seed(self):
        status,body=self.cache.get('RU-MOW');self.assertEqual(status,200)
        self.assertEqual(body['freshness'],'CURRENT');return body
    def reopen(self): self.cache=RegionSqliteCache(self.path,CENTER,self.fetch,self.clock)
    def test_expired_before_reservation_returns_history_on_reopened_cache(self):
        first=self.seed(); self.clock.now=NOW+HOUR; self.reopen()
        status,body=self.cache.get('RU-MOW')
        self.assertEqual(status,200,'V236_HISTORICAL_GAP')
        self.assertEqual(body['freshness'],'STALE')
        for k in ('receivedAt','expiresAt','regionId','locationId','sourceName','attribution','forecast'):
            self.assertEqual(body[k],first[k],k)
        self.assertEqual(len(self.calls),1)
    def test_outage_and_age_fail_closed(self):
        self.seed(); self.clock.now=NOW+3*HOUR; self.fail=True;self.reopen()
        status,body=self.cache.get('RU-MOW')
        self.assertEqual(status,200,'V236_HISTORICAL_OUTAGE')
        self.assertEqual(body['freshness'],'STALE');self.assertEqual(body['receivedAt'],NOW)
        self.assertEqual(len(self.calls),2)
        self.clock.now=NOW+25*HOUR;self.reopen()
        self.assertEqual(self.cache.get('RU-MOW')[0],503)
    def test_missing_region_and_corrupt_history_are_not_fabricated(self):
        self.seed();self.clock.now=NOW+HOUR
        self.fail=True
        self.assertEqual(self.cache.get('RU-TA')[0],503)
        self.assertEqual(self.cache.get('RU-INVALID')[0],400)
        with closing(sqlite3.connect(self.path)) as con, con:
            con.execute('UPDATE cache SET raw=? WHERE region=?',(b'{bad-json','RU-MOW'))
        self.reopen(); self.assertEqual(self.cache.get('RU-MOW')[0],503)
    def test_clock_rollback_never_converts_future_receipt_to_history(self):
        self.seed();self.clock.now=NOW-1;self.reopen()
        self.assertEqual(self.cache.get('RU-MOW')[0],503)
        self.assertEqual(len(self.calls),1)
    def test_fresh_cache_reused_without_more_requests(self):
        first=self.seed();self.clock.now=NOW+1000;self.reopen()
        status,body=self.cache.get('RU-MOW')
        self.assertEqual(status,200);self.assertEqual(body,first)
        self.assertEqual(len(self.calls),1)
    def test_clock_rolls_back_during_request_no_new_receipt(self):
        def backwards(region,center,modified):
            self.clock.now=NOW-1000
            return UpstreamResult(200,http_dt(self.clock.now+HOUR),http_dt(self.clock.now-60_000),make_forecast(center,self.clock.now))
        self.cache=RegionSqliteCache(self.path,CENTER,backwards,self.clock)
        status,_=self.cache.get('RU-MOW')
        self.assertEqual(status,503,'V236_CLOCK_ROLLBACK_INFLIGHT')
        with closing(sqlite3.connect(self.path)) as con, con:
            self.assertIsNone(con.execute('SELECT raw FROM cache WHERE region=?',('RU-MOW',)).fetchone()[0])
    def test_loopback_stale_contract_and_allowlist(self):
        import json,threading,urllib.request,urllib.error
        from region_sqlite import BoundedHTTPServer
        from weather_cache import handler_factory
        self.seed();self.clock.now=NOW+HOUR
        server=BoundedHTTPServer(('127.0.0.1',0),handler_factory(self.cache))
        th=threading.Thread(target=server.serve_forever,daemon=True);th.start()
        base=f'http://127.0.0.1:{server.server_port}'
        try:
            with urllib.request.urlopen(base+'/v1/health',timeout=3) as r:
                self.assertEqual(json.load(r)['status'],'ok')
            with urllib.request.urlopen(base+'/v1/weather?regionId=RU-MOW',timeout=3) as r:
                body=json.load(r);self.assertEqual(body['freshness'],'STALE');self.assertEqual(body['expiresAt'],NOW+HOUR)
            with self.assertRaises(urllib.error.HTTPError) as e:
                urllib.request.urlopen(base+'/v2/weather/gps?lat=55.0000&lon=37.0000',timeout=3)
            self.assertIn(e.exception.code,(400,404));self.assertEqual(len(self.calls),1)
        finally:server.shutdown();server.server_close();th.join(timeout=3)
