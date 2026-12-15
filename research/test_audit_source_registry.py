import tempfile
import unittest
from pathlib import Path
from audit_source_registry import audit, VERIFIED, CANDIDATE

class RegistryTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name).resolve()
        p = self.root/"research/license-evidence/example.txt"
        p.parent.mkdir(parents=True)
        p.write_text("synthetic license")
        self.pin = {"repository":"example/tool","revision":"a"*40,"license":"MIT",
                    "status":VERIFIED,"license_evidence":"research/license-evidence/example.txt"}
        self.row = dict(self.pin, url="https://github.com/example/tool", integration="component_audit_required")
    def test_valid(self):
        self.assertFalse(audit([self.row],[self.pin],self.root)["failures"])
    def test_case_duplicate(self):
        self.assertTrue(audit([self.row,dict(self.row,repository="Example/Tool")],[self.pin],self.root)["failures"])
    def test_pin_mismatch(self):
        self.assertTrue(audit([dict(self.row,revision="b"*40)],[self.pin],self.root)["failures"])
    def test_evidence_missing(self):
        (self.root/self.pin["license_evidence"]).unlink()
        self.assertTrue(audit([self.row],[self.pin],self.root)["failures"])
    def test_unverified_cannot_look_verified(self):
        self.assertTrue(audit([dict(self.row,status=CANDIDATE)],[],self.root)["failures"])
    def test_orphan_pin(self):
        self.assertTrue(audit([], [self.pin],self.root)["failures"])
if __name__ == "__main__":
    unittest.main()
