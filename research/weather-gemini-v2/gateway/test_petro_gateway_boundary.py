"""Independent, synthetic, offline adversarial cases; no deployment or real MET requests."""
import json
import tempfile
import unittest
from pathlib import Path
from test_weather_cache import CENTER, Clock, NOW, HOUR, http_dt, make_forecast
from weather_cache import WeatherCache, UpstreamResult, strict_json

class PetroGatewayBoundaryTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.clock=Clock()
        self.db=Path(self.temp.name)/'test.sqlite'
        self.region='RU-MOW'
        self.calls=0
        self.raw=make_forecast(CENTER[self.region],NOW)
        def fetch(region,center,modified):
            self.calls+=1
            return UpstreamResult(200,http_dt(NOW+HOUR),http_dt(NOW-60_000),self.raw)
        self.cache=WeatherCache(self.db,CENTER,fetch,self.clock)
    def tearDown(self):
        self.temp.cleanup()
    def test_exponent_overflow_in_unknown_field_rejected_before_cache(self):
        self.raw=self.raw[:-1]+b',"unknown":1e999}'
        status,payload=self.cache.get(self.region)
        self.assertEqual(status,503)
        self.assertNotIn('forecast',payload)
        self.assertEqual(self.cache.health()[1]['cachedRegions'],0)
    def test_extremely_nested_input_fails_closed(self):
        self.raw=self.raw[:-1]+b',"unknown":'+b'['*2000+b'0'+b']'*2000+b'}'
        status,payload=self.cache.get(self.region)
        self.assertEqual(status,503)
        self.assertNotIn('forecast',payload)
        self.assertEqual(self.cache.health()[1]['cachedRegions'],0)
    def test_normal_unknown_finite_value_still_accepted(self):
        self.raw=self.raw[:-1]+b',"unknown":1.25}'
        status,payload=self.cache.get(self.region)
        self.assertEqual(status,200)
        self.assertEqual(payload['forecast']['unknown'],1.25)
        json.dumps(payload,allow_nan=False)

    def test_unpaired_surrogate_rejected_before_cache(self):
        self.raw=self.raw[:-1]+b',"unknown":"\\ud800"}'
        status,payload=self.cache.get(self.region)
        self.assertEqual(status,503)
        self.assertNotIn('forecast',payload)
        self.assertEqual(self.cache.health()[1]['cachedRegions'],0)

if __name__=='__main__': unittest.main()
