import hashlib
import tempfile
import unittest
from pathlib import Path
from dependency_inventory import inventory, safe_part

CAT = '''[versions]
x="1.0"
[plugins]
android={id="com.android.application",version.ref="x"}
[libraries]
a={module="demo:artifact",version.ref="x"}
compose-bom={module="demo:bom",version.ref="x"}
b={module="demo:managed"}
'''
class InventoryTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name); self.catalog=self.root/'catalog.toml'; self.catalog.write_text(CAT); self.cache=self.root/'cache'
    def put(self, group, artifact, suffix, data=b'file', bad=False):
        folder=self.cache/group/artifact/'1.0'/(('0'*40) if bad else hashlib.sha1(data).hexdigest()); folder.mkdir(parents=True,exist_ok=True); p=folder/f'{artifact}-1.0{suffix}'; p.write_bytes(data); return p
    def row(self, alias,kind='library'):
        return next(r for r in inventory(self.catalog,self.cache)['direct_requirements'] if r['alias']==alias and r['kind']==kind)
    def test_empty(self):
        self.assertEqual(inventory(self.catalog,self.cache)['counts']['MISSING'],4)
    def test_bom_managed(self): self.assertEqual(self.row('b')['status'],'BOM_MANAGED')
    def test_metadata_only_partial(self):
        self.put('demo','artifact','.pom'); self.assertEqual(self.row('a')['status'],'PARTIAL')
    def test_binary_and_metadata(self):
        self.put('demo','artifact','.pom'); self.put('demo','artifact','.aar'); self.assertEqual(self.row('a')['status'],'DIRECT_FILES_PRESENT')
    def test_bom_only(self):
        self.put('demo','bom','.pom'); self.assertEqual(self.row('compose-bom')['status'],'DIRECT_FILES_PRESENT')
    def test_plugin_marker(self):
        self.put('com.android.application','com.android.application.gradle.plugin','.pom'); self.assertEqual(self.row('android','plugin-marker')['status'],'DIRECT_FILES_PRESENT'); self.assertEqual(self.row('android','plugin-implementation')['status'],'MISSING')
    def test_corruption(self):
        self.put('demo','artifact','.jar',bad=True); self.assertEqual(self.row('a')['status'],'HASH_MISMATCH')
    def test_sources_not_binary(self):
        self.put('demo','artifact','.pom'); self.put('demo','artifact','-sources.jar'); self.assertEqual(self.row('a')['status'],'PARTIAL')
    def test_symlink(self):
        p=self.put('demo','artifact','.pom'); target=p.with_suffix('.other'); p.rename(target); p.symlink_to(target); self.assertEqual(self.row('a')['status'],'MISSING')
    def test_invalid_coordinate(self):
        for s in ('..','a/b','a\\b',''):
            with self.assertRaises(ValueError): safe_part(s)
    def test_no_false_build_claim(self): self.assertFalse(inventory(self.catalog,self.cache)['android_build_confirmed'])
if __name__=='__main__': unittest.main()
