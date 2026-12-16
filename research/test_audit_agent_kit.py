import copy
import hashlib
import json
import unittest
from audit_agent_kit import ROOT, git_blob, safe_path, validate

class AgentKitTests(unittest.TestCase):
    def setUp(self):
        self.lock = json.loads((ROOT / "research/AGENT_KIT_LOCK.json").read_text())
        self.pins = json.loads((ROOT / "research/PRIORITY_REVISIONS.json").read_text())

    def test_real_kit(self):
        self.assertEqual(validate(self.lock, self.pins, ROOT), [])

    def test_unknown_revision(self):
        self.lock["sources"][0]["revision"] = "0" * 40
        self.assertTrue(validate(self.lock, self.pins, ROOT))

    def test_bad_path(self):
        self.lock["sources"][0]["path"] = "../SKILL.md"
        self.assertTrue(validate(self.lock, self.pins, ROOT))
        for value in ("/a", "a/../b", "a//b", "a/./b", "a?b"):
            self.assertFalse(safe_path(value))

    def test_duplicate_source(self):
        self.lock["sources"].append(copy.deepcopy(self.lock["sources"][0]))
        self.assertTrue(validate(self.lock, self.pins, ROOT))

    def test_unknown_reference(self):
        self.lock["skills"][0]["sources"] = ["unknown"]
        self.assertTrue(validate(self.lock, self.pins, ROOT))

    def test_bad_local_path(self):
        self.lock["skills"][0]["path"] = "../SKILL.md"
        self.assertTrue(validate(self.lock, self.pins, ROOT))

    def test_blob_hash(self):
        self.assertEqual(git_blob(b"hello\n"), "ce013625030ba8dba906f756967f9e9ca394464a")
        self.assertNotEqual(git_blob(b"hello"), git_blob(b"hello\n"))

if __name__ == "__main__":
    unittest.main()
