import json, tempfile, pathlib, unittest, threading, urllib.request, urllib.error
from http.server import ThreadingHTTPServer
from test_weather_cache import Clock, HOUR, CENTER, DELAY, http_dt, make_forecast
from weather_cache import WeatherCache, UpstreamResult, handler_factory
from gps_weather_cell import GpsCell, GpsCellCache, gps_handler_factory, parse_gps_target

class GpsCellWeatherTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.db=pathlib.Path(self.temp.name)/'weather.sqlite3'; self.clock=Clock(); self.calls=[]
        self.region=WeatherCache(self.db,CENTER,self.fetch,self.clock)
        self.gps=GpsCellCache(self.db,self.fetch,self.clock,max_cells=2)
    def tearDown(self): self.temp.cleanup()
    def fetch(self,key,center,modified):
        self.calls.append((key,center.copy(),modified))
        return UpstreamResult(200,http_dt(self.clock.now+HOUR),http_dt(self.clock.now-60_000),make_forecast(center,self.clock.now))
    def test_strict_coarse_cell_no_raw_gps_or_extra_params(self):
        cell=parse_gps_target('/v2/weather/gps?lat=55.07&lon=38.78')
        self.assertEqual(cell,GpsCell('55.07','38.78'))
        for path in ['/v2/weather/gps?lat=55.071&lon=38.78','/v2/weather/gps?lat=-0.00&lon=38.78','/v2/weather/gps?lat=55.07&lon=180.00','/v2/weather/gps?lat=90.01&lon=38.78','/v2/weather/gps?lat=5e1&lon=38.78','/v2/weather/gps?lat=55.07&lat=55.08&lon=38.78','/v2/weather/gps?lat=55.07&lon=38.78&id=abc','https://example.test/v2/weather/gps?lat=55.07&lon=38.78','/v2/weather/gps?lat=55.07&lon=NaN','/v2/weather/gps?lat=055.07&lon=38.78']:
            with self.subTest(path=path): self.assertIsNone(parse_gps_target(path))
        self.assertEqual(parse_gps_target('/v2/weather/gps?lat=0.00&lon=-180.00'),GpsCell('0.00','-180.00'))
        self.assertEqual(self.calls,[])
    def test_separate_provenance_cache_and_global_rate(self):
        a=GpsCell('55.07','38.78'); status,body=self.gps.get_cell(a)
        self.assertEqual(status,200); self.assertEqual(body['schemaVersion'],3); self.assertEqual(body['targetKind'],'GPS_CELL')
        self.assertNotIn('regionId',body); self.assertEqual(body['locationId'],a.key); self.assertEqual(body['latitude'],a.latitude); self.assertEqual(body['longitude'],a.longitude)
        self.assertEqual(len(self.calls),1); self.assertEqual(self.region.get('RU-MOW')[0],503)
        reopened=GpsCellCache(self.db,self.fetch,self.clock,max_cells=2)
        self.assertEqual(reopened.get_cell(a),(status,body)); self.assertEqual(len(self.calls),1)
        self.clock.now+=1000; self.assertEqual(self.region.get('RU-MOW')[0],200)
        self.assertEqual(self.region.health()[1]['cachedRegions'],1)
    def test_cap_and_reservation_survive_restart(self):
        a,b,c=GpsCell('55.07','38.78'),GpsCell('55.08','38.78'),GpsCell('55.09','38.78')
        self.assertEqual(self.gps.get_cell(a)[0],200); self.clock.now+=1000
        self.assertEqual(self.gps.get_cell(b)[0],200); self.clock.now+=1000
        self.assertEqual(self.gps.get_cell(c)[0],503); self.assertEqual(len(self.calls),2)
        self.clock.now+=HOUR+1; self.assertEqual(GpsCellCache(self.db,self.fetch,self.clock,max_cells=2).get_cell(a)[0],503)
        self.clock.now+=48*HOUR; self.assertEqual(GpsCellCache(self.db,self.fetch,self.clock,max_cells=2).get_cell(c)[0],200)
    def test_foreign_coordinate_and_concurrent_duplicate(self):
        a=GpsCell('55.07','38.78'); started=threading.Event(); release=threading.Event(); outcomes=[]
        def wrong(key,center,modified):
            self.calls.append((key,center,modified)); started.set(); self.assertTrue(release.wait(5))
            foreign=dict(center,lat='55.08')
            return UpstreamResult(200,http_dt(self.clock.now+HOUR),http_dt(self.clock.now-60_000),make_forecast(foreign,self.clock.now))
        gps=GpsCellCache(self.db,wrong,self.clock,max_cells=2)
        t1=threading.Thread(target=lambda:outcomes.append(gps.get_cell(a)[0])); t1.start(); self.assertTrue(started.wait(5))
        t2=threading.Thread(target=lambda:outcomes.append(gps.get_cell(a)[0])); t2.start(); release.set(); t1.join(5); t2.join(5)
        self.assertEqual(sorted(outcomes),[503,503]); self.assertEqual(len(self.calls),1)
        self.assertEqual(gps.get_cell(a)[0],503)
    def test_default_region_handler_does_not_enable_gps(self):
        def request(handler,path):
            server=ThreadingHTTPServer(('127.0.0.1',0),handler); t=threading.Thread(target=server.serve_forever,daemon=True); t.start()
            try:
                try:
                    with urllib.request.urlopen(f'http://127.0.0.1:{server.server_port}'+path,timeout=3) as r: return r.status,json.loads(r.read())
                except urllib.error.HTTPError as e: return e.code,json.loads(e.read())
            finally: server.shutdown(); server.server_close(); t.join(3)
        path='/v2/weather/gps?lat=55.07&lon=38.78'
        self.assertEqual(request(handler_factory(self.region),path)[0],404); self.assertEqual(self.calls,[])
        self.assertEqual(request(gps_handler_factory(self.region,self.gps),path)[0],200)
        self.assertEqual(len(self.calls),1)
        self.assertEqual(request(gps_handler_factory(self.region,self.gps),path+'&x=1')[0],400)
        self.assertEqual(len(self.calls),1)
