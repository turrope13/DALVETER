import hashlib
from pathlib import Path
import stat
import tempfile
import unittest
import zipfile
from import_gradle import extract_verified, pin

class ImportTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);self.p=Path(self.tmp.name)
        self.zip=self.p/'input.zip';self.dest=self.p/'dest';self.root='gradle-8.9'
    def archive(self,extra=(),base=True):
        with zipfile.ZipFile(self.zip,'w') as z:
            if base:
                z.writestr(self.root+'/bin/gradle','fixture');z.writestr(self.root+'/lib/core.jar','fixture')
            for k,v in extra: z.writestr(k,v)
        return hashlib.sha256(self.zip.read_bytes()).hexdigest()
    def run_import(self,digest): return extract_verified(self.zip,self.dest,self.root,digest)
    def test_valid(self):
        e=self.run_import(self.archive());self.assertEqual(e.read_text(),'fixture');self.assertTrue(e.stat().st_mode & stat.S_IXUSR)
    def test_hash(self):
        self.archive();self.assertRaises(ValueError,self.run_import,'0'*64);self.assertFalse(self.dest.exists())
    def test_existing(self):
        d=self.archive();self.dest.mkdir();(self.dest/'old').write_text('keep');self.assertRaises(ValueError,self.run_import,d);self.assertEqual((self.dest/'old').read_text(),'keep')
    def test_traversal(self): self.assertRaises(ValueError,self.run_import,self.archive([(self.root+'/../escape','x')]))
    def test_absolute(self): self.assertRaises(ValueError,self.run_import,self.archive([('/etc/a','x')]))
    def test_backslash(self): self.assertRaises(ValueError,self.run_import,self.archive([(self.root+'/a\\b','x')]))
    def test_foreign_root(self): self.assertRaises(ValueError,self.run_import,self.archive([('other/a','x')]))
    def test_missing(self): self.assertRaises(ValueError,self.run_import,self.archive(base=False))
    def test_symlink(self):
        n=zipfile.ZipInfo(self.root+'/link');n.create_system=3;n.external_attr=(stat.S_IFLNK|0o777)<<16
        self.assertRaises(ValueError,self.run_import,self.archive([(n,'/tmp')]))
    def test_case_collision(self): self.assertRaises(ValueError,self.run_import,self.archive([(self.root+'/BIN/GRADLE','x')]))
    def test_file_parent(self): self.assertRaises(ValueError,self.run_import,self.archive([(self.root+'/lib/core.jar/child','x')]))
    def test_pin(self): self.assertEqual(pin('distributionUrl=https\\://services.gradle.org/distributions/gradle-8.9-bin.zip\ndistributionSha256Sum='+'a'*64),('gradle-8.9','a'*64))
    def test_no_pin(self): self.assertRaises(ValueError,pin,'distributionUrl=https://services.gradle.org/distributions/gradle-8.9-bin.zip')
    def test_nonofficial(self): self.assertRaises(ValueError,pin,'distributionUrl=https://example.com/gradle-8.9-bin.zip\ndistributionSha256Sum='+'a'*64)

if __name__=='__main__': unittest.main()
