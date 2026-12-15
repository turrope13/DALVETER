import hashlib
import io
import tarfile
import tempfile
import unittest
from pathlib import Path
from tar_audit import audit

class TarAudit(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.p = Path(self.tmp.name) / 'a.tar.gz'
    def tearDown(self): self.tmp.cleanup()
    def make(self, rows):
        with tarfile.open(self.p, 'w:gz') as t:
            for name, kind, data in rows:
                m = tarfile.TarInfo(name); m.type = kind; m.size = len(data)
                t.addfile(m, io.BytesIO(data) if kind == tarfile.REGTYPE else None)
    def reg(self, name, data=b'abc'):
        return ('DALVETER_UNIFIED/' + name, tarfile.REGTYPE, data)
    def test_valid(self):
        self.make([self.reg('x'), self.reg('dir/a space', b'')]); r = audit(self.p)
        self.assertEqual(r['files'], 2); self.assertEqual(r['manifest']['x'], hashlib.sha256(b'abc').hexdigest())
    def test_traversal(self):
        self.make([self.reg('../x')]); self.assertRaises(ValueError, audit, self.p)
    def test_wrong_root(self):
        self.make([('other/x', tarfile.REGTYPE, b'x')]); self.assertRaises(ValueError, audit, self.p)
    def test_link(self):
        self.make([('DALVETER_UNIFIED/link', tarfile.SYMTYPE, b'')]); self.assertRaises(ValueError, audit, self.p)
    def test_fifo(self):
        self.make([('DALVETER_UNIFIED/pipe', tarfile.FIFOTYPE, b'')]); self.assertRaises(ValueError, audit, self.p)
    def test_duplicate(self):
        self.make([self.reg('X'), self.reg('x')]); self.assertRaises(ValueError, audit, self.p)
    def test_prefix(self):
        self.make([self.reg('a'), self.reg('a/b')]); self.assertRaises(ValueError, audit, self.p)
    def test_empty(self):
        self.make([]); self.assertRaises(ValueError, audit, self.p)
    def test_crc(self):
        self.make([self.reg('a')]); raw = bytearray(self.p.read_bytes()); raw[-8] ^= 1; self.p.write_bytes(raw)
        self.assertRaises((OSError, EOFError, tarfile.TarError), audit, self.p)
    def test_control(self):
        self.make([self.reg('a\tb')]); self.assertRaises(ValueError, audit, self.p)

if __name__ == '__main__': unittest.main()
