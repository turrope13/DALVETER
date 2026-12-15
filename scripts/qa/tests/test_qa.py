import hashlib
import stat
import tempfile
import unittest
import zipfile
from pathlib import Path
from dalveter_qa import run, safe_name

class QA(unittest.TestCase):
    def setUp(self): self.tmp=tempfile.TemporaryDirectory(); self.root=Path(self.tmp.name)
    def tearDown(self): self.tmp.cleanup()
    def zip(self, name='test.zip', entries=None):
        p=self.root/name
        with zipfile.ZipFile(p,'w',zipfile.ZIP_DEFLATED) as z:
            for k,v in (entries or [('app/src/Main.kt','fun main() {}')]): z.writestr(k,v)
        return p
    def codes(self,*p): return {f['code'] for f in run(p)['findings']}
    def checksum(self,p,digest=None): p.with_suffix('.sha256').write_text((digest or hashlib.sha256(p.read_bytes()).hexdigest())+'  '+p.name+'\n')
    def patch(self,name,target):
        p=self.root/name; p.write_text(f'diff --git a/{target} b/{target}\n--- a/{target}\n+++ b/{target}\n'); return p
    def test_valid(self):
        p=self.zip(); self.checksum(p); self.assertEqual(run([p])['result'],'STATIC_CHECKS_PASS')
    def test_missing_hash(self): self.assertIn('CHECKSUM_ABSENT',self.codes(self.zip()))
    def test_bad_hash(self):
        p=self.zip(); self.checksum(p,'0'*64); self.assertIn('CHECKSUM_MISMATCH',self.codes(p))
    def test_wrong_hash_filename(self):
        p=self.zip(); p.with_suffix('.sha256').write_text('0'*64+'  wrong.zip'); self.assertIn('CHECKSUM_FORMAT',self.codes(p))
    def test_traversal(self): self.assertIn('UNSAFE_PATH',self.codes(self.zip(entries=[('../evil','x')])))
    def test_absolute(self): self.assertFalse(safe_name('/etc/passwd'))
    def test_windows(self): self.assertFalse(safe_name('C:/evil')); self.assertFalse(safe_name('a\\b'))
    def test_duplicate(self): self.assertIn('DUPLICATE_PATH',self.codes(self.zip(entries=[('A.kt','a'),('a.kt','b')])))
    def test_unicode_collision(self): self.assertIn('DUPLICATE_PATH',self.codes(self.zip(entries=[('é','a'),('e\u0301','b')])))
    def test_symlink(self):
        p=self.root/'link.zip'; i=zipfile.ZipInfo('link'); i.create_system=3; i.external_attr=(stat.S_IFLNK|0o777)<<16
        with zipfile.ZipFile(p,'w') as z: z.writestr(i,'../x')
        self.assertIn('SYMLINK',self.codes(p))
    def test_ratio(self): self.assertIn('ENTRY_LIMIT',self.codes(self.zip(entries=[('huge','0'*2_000_000)])))
    def test_bad_zip(self):
        p=self.root/'bad.zip'; p.write_bytes(b'broken'); self.assertIn('INVALID_ZIP',self.codes(p))
    def test_crc(self):
        p=self.root/'crc.zip'
        with zipfile.ZipFile(p,'w') as z: z.writestr('x',b'UNIQUE_CONTENT')
        p.write_bytes(p.read_bytes().replace(b'UNIQUE_CONTENT',b'BROKEN_CONTENT')); self.assertIn('INVALID_ZIP',self.codes(p))
    def test_sensitive(self): self.assertIn('SENSITIVE_FILE',self.codes(self.zip(entries=[('app/release.jks','dummy')])))
    def test_patch_overlap(self): self.assertIn('PATCH_OVERLAP',self.codes(self.patch('a.patch','app/Main.kt'),self.patch('b.patch','app/Main.kt')))
    def test_patch_traversal(self): self.assertIn('PATCH_UNSAFE_PATH',self.codes(self.patch('a.patch','../evil')))
    def test_patch_ambiguous(self): self.assertIn('PATCH_HEADER_UNSUPPORTED',self.codes(self.patch('a.patch','a b')))
    def test_zip_overlap(self): self.assertIn('ZIP_CONTENT_OVERLAP',self.codes(self.zip('a.zip',[('a','1')]),self.zip('b.zip',[('a','2')])))
    def test_manifest(self):
        s='<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:debuggable="true" android:usesCleartextTraffic="true"><service android:name="S" android:exported="true"/><receiver android:name="R"><intent-filter/></receiver></application></manifest>'
        self.assertTrue({'MANIFEST_DEBUGGABLE','MANIFEST_USESCLEARTEXTTRAFFIC','EXPORTED_COMPONENT_REVIEW','EXPORTED_UNSPECIFIED'}<=self.codes(self.zip(entries=[('AndroidManifest.xml',s)])))
    def test_xml_dtd(self): self.assertIn('XML_DTD',self.codes(self.zip(entries=[('AndroidManifest.xml','<!DOCTYPE x><manifest/>')])))
    def test_prefix_collision(self): self.assertIn('PATH_PREFIX_COLLISION',self.codes(self.zip(entries=[('folder','x'),('folder/file','x')])))
    def test_patch_sidecar_isolated(self):
        z=self.zip('same.zip'); self.checksum(z); p=self.patch('same.patch','app/Main.kt')
        self.assertIn('CHECKSUM_ABSENT',self.codes(p)); self.assertNotIn('CHECKSUM_FORMAT',self.codes(p))
    def test_unknown(self): self.assertIn('UNSUPPORTED_INPUT',self.codes(self.root/'x.txt'))
    def test_unavailable(self): self.assertIn('READ_FAILURE',self.codes(self.root/'x.zip'))
if __name__=='__main__': unittest.main()
