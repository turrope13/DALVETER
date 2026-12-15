import copy
import json
import unittest
from release_inventory import ROOT, validate

class ReleaseInventoryChecks(unittest.TestCase):
    def setUp(self):
        self.matrix = json.loads((ROOT / "research/RELEASE_MATRIX.json").read_text())
        self.historical = json.loads((ROOT / "FEATURE_MATRIX.json").read_text())

    def check(self, matrix):
        return validate(matrix, self.historical, ROOT)

    def test_seed_inventory_valid(self):
        self.assertEqual(self.check(self.matrix), [])

    def test_historical_id_cannot_be_dropped(self):
        self.matrix["features"].pop(0)
        self.assertTrue(self.check(self.matrix))

    def test_duplicate_id_rejected(self):
        self.matrix["features"].append(copy.deepcopy(self.matrix["features"][0]))
        self.assertTrue(self.check(self.matrix))

    def test_missing_app_tree_rejected(self):
        self.matrix.pop("baseline_app_tree")
        self.assertTrue(self.check(self.matrix))

    def test_stale_host_evidence_rejected(self):
        row = next(r for r in self.matrix["features"] if r["host_status"] == "PASS")
        row["host_evidence"]["sha"] = "0" * 40
        self.assertTrue(self.check(self.matrix))

    def test_android_pass_cannot_be_inferred(self):
        self.matrix["features"][0]["android_status"] = "PASS"
        self.assertTrue(self.check(self.matrix))

    def test_gate_cannot_be_closed_by_inventory(self):
        self.matrix["gates"][0]["state"] = "PASS"
        self.assertTrue(self.check(self.matrix))

    def test_missing_source_reference_rejected(self):
        row = next(r for r in self.matrix["features"] if r["origin"] == "current")
        row["files"] = ["does-not-exist"]
        self.assertTrue(self.check(self.matrix))

    def test_unreviewed_scope_cannot_be_promoted(self):
        self.matrix["features"][0]["scope"] = "RELEASE_READY"
        self.assertTrue(self.check(self.matrix))
