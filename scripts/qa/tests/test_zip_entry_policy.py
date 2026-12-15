import stat
import tempfile
import unittest
import zipfile
from pathlib import Path
from dalveter_qa import run

class ZipEntryPolicy(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.path = Path(self.tmp.name) / 'fixture.zip'
    def tearDown(self):
        self.tmp.cleanup()
    def codes(self):
        return {f['code'] for f in run([self.path])['findings']}
    def test_nul_name(self):
        with zipfile.ZipFile(self.path, 'w') as z:
            z.writestr('abcXYZ', b'x')
        self.path.write_bytes(self.path.read_bytes().replace(b'abcXYZ', b'abc\x00YZ'))
        self.assertIn('UNSAFE_PATH', self.codes())
    def member(self, name, mode):
        i = zipfile.ZipInfo(name)
        i.create_system = 3
        i.external_attr = mode << 16
        with zipfile.ZipFile(self.path, 'w') as z:
            z.writestr(i, b'' if name.endswith('/') else b'x')
    def test_fifo(self):
        self.member('fifo', stat.S_IFIFO | 0o644)
        self.assertIn('UNSUPPORTED_FILE_TYPE', self.codes())
    def test_directory_mismatch(self):
        self.member('directory/', stat.S_IFREG | 0o644)
        self.assertIn('UNSUPPORTED_FILE_TYPE', self.codes())
    def test_regular(self):
        self.member('x', stat.S_IFREG | 0o644)
        self.assertNotIn('UNSUPPORTED_FILE_TYPE', self.codes())
    def test_directory(self):
        self.member('dir/', stat.S_IFDIR | 0o755)
        self.assertNotIn('UNSUPPORTED_FILE_TYPE', self.codes())

if __name__ == '__main__':
    unittest.main()
