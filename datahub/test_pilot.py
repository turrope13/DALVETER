import csv
import json
import sqlite3
import tempfile
import unittest
from pathlib import Path
from .demo import DAY, fixture, run
from .packages import encode
from .pilot import inspect, process
from .sources.pilot import build, HERE

EXAMPLES = Path(__file__).with_name("examples")
REGION = "RU-TOM"


class Pilot(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.store = self.root / "editor.sqlite"

    def review(self, version, day=DAY):
        return process(self.store, EXAMPLES / f"{version}.json", REGION, day,
                       EXAMPLES / f"{version}.review.json")

    def test_examples_are_android_payloads(self):
        target = self.root / "packets"
        run(target)
        for version in (62, 63, 64):
            result = self.review(version)
            payload = (target / str(version) / "payload.json").read_bytes()
            self.assertEqual(payload, encode(result["changes"]))
            self.assertEqual(payload, Path(f"app/src/testDebug/resources/d001/{version}-payload.json").read_bytes())
        self.assertEqual(result["changes"][0]["status"], "cancelled")
        db = sqlite3.connect(self.store)
        self.addCleanup(db.close)
        self.assertEqual(db.execute("SELECT COUNT(*) FROM reviews").fetchone()[0], 3)

    def test_scope_and_calendar(self):
        original = fixture()
        draft = fixture(version=2)
        for edits, expected in [
            (dict(scope="other waters"), "scope_conflict"), (dict(region="RU-SAM"), "outside_region"),
            (dict(effective="2026-01-16"), "future"), (dict(version=1, document="new"), "conflict"),
            (dict(source="https://fish.gov.ru/"), "unverified_source"),
            (dict(origin={**draft["origin"], "title": dict(url="https://example.com/", point="p")}),
             "unverified_source")]:
            with self.subTest(expected=expected):
                row = dict(draft, **edits)
                self.assertEqual(inspect([row], {row["id"]: original}, REGION, DAY)[row["id"]]["state"], expected)
        self.assertEqual(inspect([draft], {}, REGION, "2028-01-01")[draft["id"]]["state"], "stale")

    def test_no_inherited_approval_or_conflicting_editions(self):
        row = fixture()
        self.assertIsNone(inspect([row], {}, REGION, DAY)[row["id"]]["pending"]["review"])
        another = dict(row, values=dict(row["values"], body="different"))
        self.assertEqual(inspect([row, another], {}, REGION, DAY)[row["id"]]["state"], "conflict")

    def test_review_bound_to_bytes_date_and_history(self):
        with self.assertRaises(ValueError):
            self.review(62, "2026-01-16")
        local = self.root / "changed.json"
        local.write_bytes((EXAMPLES / "62.json").read_bytes() + b" ")
        with self.assertRaises(ValueError):
            process(self.store, local, REGION, DAY, EXAMPLES / "62.review.json")
        self.review(62)
        with self.assertRaises(ValueError):
            self.review(62)
        result = process(self.store, EXAMPLES / "63.json", REGION, DAY)
        self.assertEqual(result["items"]["lab-perch"]["diff"]["values"]["from"]["title"], "Окунь")
        self.assertEqual(result["items"]["lab-pike"]["state"], "unchanged")

    def test_partial_review_and_forged_evidence(self):
        for defect in ("partial", "fingerprint", "proof", "cancelled"):
            batch = json.loads((EXAMPLES / "62.review.json").read_bytes())
            item = batch["decisions"]["lab-pike"]
            if defect == "partial":
                del batch["decisions"]["lab-perch"]
            elif defect == "fingerprint":
                item["fingerprint"] = "0"*64
            elif defect == "proof":
                item["review"]["proof"] = "https://example.net/"
            else:
                item["status"] = defect
            path = self.root / "decision.json"
            path.write_bytes(encode(batch))
            with self.assertRaises(ValueError):
                process(self.store, EXAMPLES / "62.json", REGION, DAY, path)
        self.assertTrue(self.review(62)["committed"])

    def test_omission_cannot_change_snapshot(self):
        self.review(62)
        path = self.root / "missing.json"
        path.write_bytes(encode([fixture(version=2)]))
        result = process(self.store, path, REGION, DAY)
        self.assertEqual(result["items"]["lab-pike"]["state"], "missing")
        approval = self.root / "approval.json"
        approval.write_bytes(encode(dict(digest=result["digest"], decisions={})))
        with self.assertRaisesRegex(ValueError, "quarantine"):
            process(self.store, path, REGION, DAY, approval)
        self.assertTrue(self.review(63)["committed"])

    def test_duplicate_keys(self):
        path = self.root / "duplicate.json"
        path.write_bytes(b'[{"id":"a","id":"b"}]')
        with self.assertRaisesRegex(ValueError, "duplicate JSON"):
            process(self.store, path, REGION, DAY)

    def test_no_legal_inference(self):
        for name, data in build().items():
            self.assertEqual((HERE / name).read_bytes(), data.encode())
        def rows(name):
            with (HERE / name).open(encoding="utf-8") as file:
                return {r["id"]: r for r in csv.DictReader(file)}
        links = rows("pilot-links.csv")
        keys = set(rows("registry.csv")) | set(links)
        regions = rows("pilot-regions.csv")
        self.assertEqual(set(regions), set(rows("regions.csv")))
        for row in regions.values():
            self.assertEqual(row["legal_coverage"], "unknown")
            for column in ("basin_candidates", "acts", "registers", "regional_news"):
                for key in row[column].split("|"):
                    self.assertIn(key, keys | {"unknown"})
                    if key in links:
                        self.assertEqual(links[key]["access"], "manual_only")
                        self.assertTrue(links[key]["scope"] == "*" or row["id"] in links[key]["scope"].split("|"))
        self.assertEqual(set(regions["RU-TUL"]["basin_candidates"].split("|")), {"basin-ach", "basin-vk"})

    def test_preflight_guards_against_reusing_catalog_ids_or_revisions(self):
        from .audit_catalog import audit, BUNDLED
        self.assertTrue(audit(BUNDLED)["pilot_preflight"])
        local = self.root / "catalog.json"
        for revision, key in [(62, "other"), (61, "lab-perch")]:
            local.write_bytes(encode(dict(revision=revision, articles=[{"id": key}])))
            self.assertFalse(audit(local)["pilot_preflight"])
        local.write_bytes(encode(dict(revision=61, articles=[{"id": "a"}, {"id": "a"}])))
        with self.assertRaises(ValueError):
            audit(local)
