import json
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
from performance_audit import audit, RULES, SIGNALS

MAN='app/src/main/AndroidManifest.xml'
SRC='app/src/main/java/Main.kt'
ASSET='app/src/main/assets/'
RES='app/src/main/res/drawable/'

def png(w,h): return b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR'+struct.pack('>II',w,h)

class PerformanceTests(unittest.TestCase):
    def run_audit(self, changes=None, budgets=None, prefix='', strip=False, replace=False):
        files={} if replace else {MAN:'<manifest><application/></manifest>',SRC:'class Main'}
        files.update(changes or {})
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/'app.zip'
            with zipfile.ZipFile(path,'w') as z:
                for name,data in files.items(): z.writestr(prefix+name,data)
            return audit(path,strip,budgets)
    def codes(self,r): return {f['code'] for f in r['findings']}
    def test_clean(self): self.assertEqual(self.run_audit()['result'],'STATIC_CHECKS_PASS')
    def test_wrapped(self): self.assertEqual(self.run_audit(prefix='root/',strip=True)['result'],'STATIC_CHECKS_PASS')
    def test_ambiguous(self): self.assertEqual(self.run_audit({'settings.gradle.kts':'include(":app")'},strip=True)['result'],'BLOCKED')
    def test_unsafe(self): self.assertEqual(self.run_audit({'../bad':'a'})['result'],'BLOCKED')
    def test_empty(self): self.assertEqual(self.run_audit(replace=True)['result'],'BLOCKED')
    def test_invalid_budget_key(self): self.assertEqual(self.run_audit(budgets={'fake':1})['result'],'BLOCKED')
    def test_invalid_budget_value(self): self.assertEqual(self.run_audit(budgets={'image_pixels':0})['result'],'BLOCKED')
    def test_invalid_budget_bool(self): self.assertEqual(self.run_audit(budgets={'image_pixels':True})['result'],'BLOCKED')
    def test_asset_budget(self): self.assertIn('TOTAL_ASSET_BUDGET',self.codes(self.run_audit({ASSET+'x':'abc'}, {'asset_bytes':2})))
    def test_asset_single(self): self.assertIn('LARGE_ASSET',self.codes(self.run_audit({ASSET+'x':'abc'}, {'single_asset_bytes':2})))
    def test_res_budget(self): self.assertIn('TOTAL_RESOURCE_BUDGET',self.codes(self.run_audit({RES+'x':'abc'}, {'resource_bytes':2})))
    def test_res_single(self): self.assertIn('LARGE_RESOURCE',self.codes(self.run_audit({RES+'x':'abc'}, {'single_resource_bytes':2})))
    def test_budget_boundary(self): self.assertNotIn('LARGE_ASSET',self.codes(self.run_audit({ASSET+'x':'abc'}, {'single_asset_bytes':3})))
    def test_png_large(self): self.assertIn('LARGE_PNG_DIMENSIONS',self.codes(self.run_audit({RES+'x.png':png(5000,5000)})))
    def test_png_normal(self): self.assertNotIn('LARGE_PNG_DIMENSIONS',self.codes(self.run_audit({RES+'x.png':png(100,100)})))
    def test_png_invalid(self): self.assertIn('PNG_HEADER_REVIEW',self.codes(self.run_audit({RES+'x.png':b'broken'})))
    def test_png_zero(self): self.assertIn('PNG_HEADER_REVIEW',self.codes(self.run_audit({RES+'x.png':png(0,100)})))
    def test_duplicate(self):
        r=self.run_audit({ASSET+'a':b'a'*5000,RES+'b':b'a'*5000}); self.assertIn('IDENTICAL_RESOURCE_CONTENT',self.codes(r)); self.assertEqual(r['size_bytes']['duplicate_candidate_bytes'],5000)
    def test_not_duplicate(self): self.assertNotIn('IDENTICAL_RESOURCE_CONTENT',self.codes(self.run_audit({ASSET+'a':b'a'*5000,RES+'b':b'b'*5000})))
    def test_small_duplicates_ignored(self): self.assertNotIn('IDENTICAL_RESOURCE_CONTENT',self.codes(self.run_audit({ASSET+'a':'x',RES+'b':'x'})))
    def test_generated_excluded(self): self.assertEqual(self.run_audit({'app/build/generated/X.kt':'runBlocking {}'})['result'],'STATIC_CHECKS_PASS')
    def test_test_excluded(self): self.assertEqual(self.run_audit({'app/src/test/X.kt':'runBlocking {}'})['result'],'STATIC_CHECKS_PASS')
    def test_comments(self): self.assertEqual(self.run_audit({SRC:'// runBlocking {}\n/* Thread.sleep(1000) */'})['result'],'STATIC_CHECKS_PASS')
    def test_invalid_encoding(self): self.assertIn('TEXT_ENCODING',self.codes(self.run_audit({SRC:b'\xff'})))
    def test_long_line(self): self.assertIn('LINE_LIMIT',self.codes(self.run_audit({SRC:'x'*65537})))
    def test_long_file(self): self.assertIn('SOURCE_LIMIT',self.codes(self.run_audit({SRC:'x'*(2*1024**2+1)})))
    def test_no_source(self): self.assertIn('NO_SOURCE_INSPECTED',self.codes(self.run_audit({MAN:'<manifest/>'},replace=True)))
    def test_no_manifest(self): self.assertIn('MANIFEST_NOT_FOUND',self.codes(self.run_audit({SRC:'class Main'},replace=True)))
    def test_source_lines(self): self.assertIn('LARGE_SOURCE_FILE',self.codes(self.run_audit({SRC:'class Main\nclass More'}, {'source_lines':1})))
    def test_largest_order(self):
        r=self.run_audit({ASSET+'a':'a'*50,ASSET+'b':'b'*100}); self.assertEqual(r['largest_files'][0]['path'],ASSET+'b')
    def test_largest_limit(self): self.assertEqual(len(self.run_audit({ASSET+str(i):'a' for i in range(25)})['largest_files']),20)
    def test_offline_review(self): self.assertTrue({'OFFLINE_STATE_REVIEW','OFFLINE_STORAGE_REVIEW'}<=self.codes(self.run_audit({SRC:'val c = OkHttpClient()'})))
    def test_offline_markers(self): self.assertFalse({'OFFLINE_STATE_REVIEW','OFFLINE_STORAGE_REVIEW'} & self.codes(self.run_audit({SRC:'OkHttpClient()\nConnectivityManager\nRoomDatabase'})))
    def test_profiles(self): self.assertEqual(self.run_audit({'app/src/main/baseline-prof.txt':'Hfake'})['coverage']['profile_files'],1)
    def test_report_not_runtime(self): self.assertIn('actual offline behavior and data recovery',self.run_audit()['not_verified'])
    def test_report_does_not_echo_source(self): self.assertNotIn('fakePrivateValue',json.dumps(self.run_audit({SRC:'Thread.sleep(1000) // fakePrivateValue'})))
    def test_line(self): self.assertEqual(next(f for f in self.run_audit({SRC:'class Main\nThread.sleep(1)'})['findings'] if f['code']=='BLOCKING_SLEEP')['line'],2)
    def test_signal_keys(self): self.assertEqual(set(self.run_audit()['signals']),set(SIGNALS))

CASES={
 'BLOCKING_SLEEP':'Thread.sleep(100)', 'RUN_BLOCKING':'runBlocking {}','ALLOW_MAIN_THREAD_DB':'builder.allowMainThreadQueries()', 'STRICTMODE_PERMIT':'builder.permitNetwork()', 'BLOCKING_WAIT':'latch = CountDownLatch(1)', 'SYNC_HTTP':'client.newCall(request).execute()', 'UNBOUNDED_LOOP':'while (true) {}', 'GLOBAL_SCOPE':'GlobalScope.launch {}', 'HANDLER_REPEAT':'handler.postDelayed(r, 1000)', 'WAKE_LOCK':'manager.newWakeLock(1, tag)', 'SCREEN_ON':'window.addFlags(FLAG_KEEP_SCREEN_ON)', 'HIGH_ACCURACY':'Priority.PRIORITY_HIGH_ACCURACY', 'LOCATION_UPDATES':'requestLocationUpdates(request, callback)', 'SENSOR_LISTENER':'manager.registerListener(listener, sensor)', 'RECEIVER_REGISTER':'registerReceiver(receiver, filter)', 'OBSERVE_FOREVER':'live.observeForever(observer)', 'STATIC_CONTEXT':'static final Context context;', 'FULL_BITMAP':'BitmapFactory.decodeFile(path)', 'FULL_FILE_READ':'file.readBytes()', 'UNBOUNDED_CACHE':'val map = mutableMapOf<String,String>()', 'ALARM_EXACT':'manager.setExactAndAllowWhileIdle(t, time, p)', 'FOREGROUND_SERVICE':'startForegroundService(intent)', 'SQL_SELECT_ALL':'@Query("SELECT * FROM tracks")', 'FORCE_UNWRAP':'val x = value!!', 'EMPTY_CATCH':'catch (e: Exception) {}',
}
assert set(CASES)==set(RULES)
for code,source in CASES.items():
    def make(c,s):
        def test(self): self.assertIn(c,self.codes(self.run_audit({SRC:s})))
        return test
    setattr(PerformanceTests,'test_rule_'+code.lower(),make(code,source))

if __name__=='__main__': unittest.main()
