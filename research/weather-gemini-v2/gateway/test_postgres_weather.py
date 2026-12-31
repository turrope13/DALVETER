import concurrent.futures
import os
import threading
import unittest
from urllib.parse import urlparse
import psycopg
from postgres_weather import PostgresWeatherCache, SAFE_CENTERS_COUNT
from test_weather_cache import CENTER, Clock, NOW, HOUR, http_dt, make_forecast
from weather_cache import UpstreamResult

class TestPostgresWeather(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.dsn=os.environ['DALVETER_TEST_DATABASE_URL']
        p=urlparse(cls.dsn)
        # Test database only. Never truncate a real deployment.
        assert p.hostname in ('localhost','127.0.0.1') and p.path=='/weather_test'
        assert SAFE_CENTERS_COUNT==83

    def setUp(self):
        self.clock=Clock()
        self.calls=[]
        self.lock=threading.Lock()
        def fetch(region, center, modified):
            with self.lock:
                self.calls.append((region,modified))
            return UpstreamResult(200,http_dt(self.clock.now+HOUR),http_dt(self.clock.now-60_000),
                                  make_forecast(center,self.clock.now))
        self.fetch=fetch
        self.cache=PostgresWeatherCache(self.dsn,CENTER,self.fetch,self.clock)
        with psycopg.connect(self.dsn) as con:
            con.execute('TRUNCATE dalveter_weather_cache')
            con.execute('UPDATE dalveter_weather_global SET last_reserved=0,blocked_until=0 WHERE id=1')

    def test_persistent_restart_and_minimum_interval(self):
        code, result=self.cache.get('RU-MOW')
        self.assertEqual(code,200)
        self.assertEqual(result['regionId'],'RU-MOW')
        self.assertEqual(result['freshness'],'CURRENT')
        recreated=PostgresWeatherCache(self.dsn,CENTER,self.fetch,self.clock)
        self.assertEqual(recreated.get('RU-MOW'),(code,result))
        self.clock.now+=HOUR+1
        status,history=recreated.get('RU-MOW')
        self.assertEqual(status,200)
        self.assertEqual(history['freshness'],'STALE')
        self.assertEqual(history['receivedAt'],result['receivedAt'])
        self.assertEqual(history['expiresAt'],result['expiresAt'])
        self.assertEqual(history['forecast'],result['forecast'])
        self.assertEqual(len(self.calls),1)
        self.clock.now=NOW+3*HOUR
        self.assertEqual(recreated.get('RU-MOW')[0],200)
        self.assertEqual(len(self.calls),2)
        self.assertEqual(self.calls[1][1],http_dt(NOW-60_000))

    def test_concurrent_instances_one_upstream_reservation(self):
        other=PostgresWeatherCache(self.dsn,CENTER,self.fetch,self.clock)
        barrier=threading.Barrier(2)
        def run(cache):
            barrier.wait(timeout=5)
            return cache.get('RU-MOW')[0]
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            statuses=list(pool.map(run,[self.cache,other]))
        self.assertIn(200,statuses)
        self.assertTrue(all(x in (200,503) for x in statuses))
        self.assertEqual(len(self.calls),1)

    def test_global_rate_and_invalid_region(self):
        self.assertEqual(self.cache.get('RU-INVALID')[0],400)
        self.assertEqual(self.calls,[])
        self.assertEqual(self.cache.get('RU-MOW')[0],200)
        self.assertEqual(self.cache.get('RU-TA')[0],503)
        self.clock.now+=1000
        self.assertEqual(self.cache.get('RU-TA')[0],200)
        self.assertEqual([r for r,_ in self.calls],['RU-MOW','RU-TA'])

    def test_304_preserves_receipt_and_validator(self):
        # Expires at 4h; 304 after expiry still preserves original body/receipt.
        def first(region,center,modified):
            return UpstreamResult(200,http_dt(NOW+4*HOUR),http_dt(NOW-60_000),make_forecast(center))
        cache=PostgresWeatherCache(self.dsn,CENTER,first,self.clock)
        status,a=cache.get('RU-MOW')
        self.assertEqual(status,200)
        self.clock.now=NOW+4*HOUR
        def second(region,center,modified):
            self.assertEqual(modified,http_dt(NOW-60_000))
            return UpstreamResult(304,http_dt(self.clock.now+HOUR),None,b'')
        cache=PostgresWeatherCache(self.dsn,CENTER,second,self.clock)
        status,b=cache.get('RU-MOW')
        self.assertEqual(status,200)
        self.assertEqual(a['receivedAt'],b['receivedAt'])
        self.assertEqual(a['forecast'],b['forecast'])
        self.assertGreater(b['expiresAt'],a['expiresAt'])

    def test_429_blocks_other_regions_and_restart(self):
        def blocked(region,center,modified):
            self.calls.append((region,modified))
            return UpstreamResult(429,None,None,b'',retry_after='7200')
        c=PostgresWeatherCache(self.dsn,CENTER,blocked,self.clock)
        self.assertEqual(c.get('RU-MOW')[0],503)
        self.clock.now+=HOUR
        c=PostgresWeatherCache(self.dsn,CENTER,self.fetch,self.clock)
        self.assertEqual(c.get('RU-TA')[0],503)
        self.assertEqual(len(self.calls),1)
        self.clock.now=NOW+2*HOUR
        self.assertEqual(c.get('RU-TA')[0],200)

    def test_actual_http_fixed_region_only(self):
        import json, urllib.request, urllib.error
        from postgres_weather import BoundedHTTPServer
        from weather_cache import handler_factory
        server=BoundedHTTPServer(("127.0.0.1",0),handler_factory(self.cache))
        th=threading.Thread(target=server.serve_forever,daemon=True);th.start()
        base=f"http://127.0.0.1:{server.server_port}"
        try:
            with urllib.request.urlopen(base+"/v1/health",timeout=3) as r:
                self.assertEqual(json.load(r)["status"],"ok")
            for path in ("/v2/weather/gps?lat=55.0000&lon=37.0000",
                         "/v1/weather?url=https%3A%2F%2Fexample.com",
                         "/v1/weather?regionId=RU-MOW&regionId=RU-TA",
                         "/v1/weather?regionId=RU-INVALID"):
                with self.assertRaises(urllib.error.HTTPError) as err:
                    urllib.request.urlopen(base+path,timeout=3)
                self.assertIn(err.exception.code,(400,404))
            self.assertEqual(self.calls,[])
            with urllib.request.urlopen(base+"/v1/weather?regionId=RU-MOW",timeout=3) as r:
                body=json.load(r)
                self.assertEqual(body["regionId"],"RU-MOW")
                self.assertEqual(body["freshness"],"CURRENT")
                self.assertTrue(body["forecast"]["properties"]["timeseries"])
            self.assertEqual(len(self.calls),1)
        finally:
            server.shutdown();server.server_close();th.join(timeout=3)

    def test_expired_data_not_marked_current(self):
        self.assertEqual(self.cache.get('RU-MOW')[0],200)
        self.clock.now=NOW+HOUR
        status,result=self.cache.get('RU-MOW')
        self.assertEqual(status,200)
        self.assertEqual(result['freshness'],'STALE')
        self.assertEqual(result['expiresAt'],NOW+HOUR)
        self.assertEqual(result['receivedAt'],NOW)
        self.assertEqual(len(self.calls),1)

    def test_outage_and_age_never_promote_history(self):
        self.assertEqual(self.cache.get('RU-MOW')[0],200)
        self.clock.now=NOW+3*HOUR
        def fail(*args): raise OSError('synthetic unavailable')
        reopened=PostgresWeatherCache(self.dsn,CENTER,fail,self.clock)
        status,result=reopened.get('RU-MOW')
        self.assertEqual(status,200)
        self.assertEqual(result['freshness'],'STALE')
        self.assertEqual(result['expiresAt'],NOW+HOUR)
        self.clock.now=NOW+25*HOUR
        self.assertEqual(reopened.get('RU-MOW')[0],503)

if __name__=='__main__':
    unittest.main()
