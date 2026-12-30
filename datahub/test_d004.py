import copy
import csv
import json
import sqlite3
import tempfile
import unittest
from contextlib import closing
from pathlib import Path
from cryptography.hazmat.primitives.asymmetric import ec
from .demo import DAY, URL, fixture
from .model import validate
from .multilab import documents, FIXTURES, REGION, run
from .packages import apply, build, current, encode, rollback, SIGN
from .pilot import history, inspect, process


class CrossCategory(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.store = self.root / "edits.sqlite"
        self.path = self.root / "local.json"
        self.first, self.second = documents()
        self.rows = {r["id"]: r for r in self.first}
        self.args = (self.store, self.path, REGION, DAY)

    def test_delivery_correction_and_archive(self):
        folder = self.root / "replay"
        report = run(folder)
        self.assertEqual([r["disposition"] for r in report["history"]],
                         ["observed", "accepted", "observed", "deferred", "accepted"])
        version, final = current(folder / "delivery.sqlite")
        self.assertEqual(version, 2)
        self.assertEqual(len(final), 13)
        self.assertEqual(final["lab-guide"]["status"], "cancelled")
        self.assertEqual(final["lab-price"]["values"]["amount"], "2.00")
        self.assertIn("исправлено", final["lab-fish"]["values"]["title"])
        self.assertEqual({r["values"]["group"] for r in final.values() if r["category"] == "species"},
                         {"FISH", "MAMMALS", "PLANTS", "FUNGI"})
        rollback(folder / "delivery.sqlite")
        self.assertEqual(current(folder / "delivery.sqlite")[1]["lab-guide"]["status"], "confirmed")

    def test_defer_reject_and_repeated_reads(self):
        self.path.write_bytes(encode(self.first))
        digest = process(*self.args)["digest"]
        self.assertEqual(process(*self.args)["digest"], digest)
        for action in ("deferred", "rejected"):
            process(*self.args, disposition=action, reason="test", expected_digest=digest)
            self.assertEqual(process(*self.args)["disposition"], action)
        self.assertEqual(len(history(self.store, REGION)), 3)
        with self.assertRaisesRegex(ValueError, "rejected"):
            process(*self.args, approvals=FIXTURES / "1.review.json")
        with closing(sqlite3.connect(self.store)) as db:
            self.assertEqual(db.execute("SELECT COUNT(*) FROM reviews").fetchone()[0], 0)

    def test_old_decision_and_missing_coverage(self):
        self.path.write_bytes(encode(self.first))
        previous = process(*self.args)
        process(*self.args, approvals=FIXTURES / "1.review.json")
        self.path.write_bytes(encode(self.second[1:]))
        with self.assertRaisesRegex(ValueError, "stale"):
            process(*self.args, disposition="deferred", reason="review", expected_digest=previous["digest"])
        result = process(*self.args)
        self.assertEqual(result["coverage"]["missing"], ["lab-animal"])
        self.assertEqual(result["coverage"]["legal_permission"], "not_assessed")
        self.assertIn("lab-fish", result["queue"])
        self.assertEqual(result["items"]["lab-fish"]["diff"]["values"]["from"]["title"], "Учебная рыба")
        with closing(sqlite3.connect(self.store)) as db:
            snapshot = json.loads(db.execute("SELECT snapshot FROM reviews").fetchone()[0])
        self.assertEqual(snapshot["lab-animal"]["status"], "confirmed")

    def test_two_ids_same_clause_and_duplicate_sources(self):
        row = self.rows["lab-link"]
        other = dict(row, id="lab-other", source="https://example.org/other")
        self.assertEqual({r["state"] for r in inspect([row, other], {}, REGION, DAY).values()}, {"conflict"})
        same = dict(other, id=row["id"])
        grouped = inspect([row, same], {}, REGION, DAY)[row["id"]]
        self.assertEqual(grouped["state"], "conflict")
        self.assertEqual(set(grouped["sources"]), {URL, other["source"]})
        changed = dict(row, source=other["source"], version=2)
        change = inspect([changed], {row["id"]: row}, REGION, DAY)[row["id"]]
        self.assertEqual(change["state"], "unverified_source")
        self.assertEqual(change["diff"]["source"]["from"], URL)

    def test_draft_never_published(self):
        row = copy.deepcopy(self.rows["lab-link"])
        row["values"]["kind"] = "draft"
        self.assertEqual(inspect([row], {}, REGION, DAY)[row["id"]]["state"], "draft")
        with self.assertRaisesRegex(ValueError, "draft"):
            build([dict(row, status="confirmed", review=fixture()["review"])], 1, 0, DAY, self.fail)

    def test_price_dates_and_directory_integrity(self):
        price = self.rows["lab-price"]
        self.assertEqual(inspect([price], {}, REGION, DAY)["lab-price"]["state"], "unlinked_price")
        for change in (dict(quoted_on="2027-01-01"), dict(amount="-50"), dict(currency="unknown")):
            with self.assertRaises(ValueError):
                validate(dict(price, values=dict(price["values"], **change), status="review", review=None))
        key = ec.generate_private_key(ec.SECP256R1())
        packet = build([dict(price, status="confirmed", review=fixture()["review"])], 1, 0, DAY,
                       lambda data: key.sign(data, SIGN))
        db = self.root / "packets"
        with self.assertRaisesRegex(ValueError, "owner"):
            apply(db, packet, key.public_key(), DAY)
        self.assertEqual(current(db), (0, {}))

    def test_only_organizational_forms(self):
        row = copy.deepcopy(self.rows["lab-org"])
        row["values"]["business_channel"] = "mailto:example@example.invalid"
        with self.assertRaises(ValueError):
            inspect([row], {}, REGION, DAY)
        row["values"]["business_channel"] = "https://example.org/unreviewed"
        self.assertEqual(inspect([row], {}, REGION, DAY)["lab-org"]["state"], "unverified_source")

    def test_all_sources_remain_offline(self):
        with Path("SOURCE_MATRIX.csv").open(encoding="utf-8") as file:
            rows = list(csv.DictReader(file))
        self.assertEqual(len({r["id"] for r in rows}), len(rows))
        self.assertEqual([r["id"] for r in rows if r["selected_d004"] == "true"], ["prim-fish"])
        self.assertTrue(all(r["decision"] == "HOLD" and r["url"].startswith("https://") for r in rows))

    def test_read_only_coverage_and_expiry(self):
        from .coverage import summarize
        self.path.write_bytes(encode(self.first))
        process(*self.args, approvals=FIXTURES / "1.review.json")
        self.path.write_bytes(encode(self.second))
        digest = process(*self.args)["digest"]
        process(*self.args, disposition="deferred", reason="pending", expected_digest=digest)
        current_view = summarize(self.store, REGION, DAY)
        self.assertEqual(current_view["inventory"]["species"]["confirmed"], 4)
        self.assertIn("map", current_view["missing_categories"])
        self.assertEqual(current_view["pending"][digest]["state"], "deferred")
        self.assertEqual(summarize(self.store, REGION, "2028-01-01")["inventory"]["species"]["stale"], 4)
        self.assertEqual(summarize(self.store, "RU-TOM", DAY)["inventory"], {})
        self.assertEqual(current_view["legal_coverage"], "unknown")
        process(*self.args, approvals=FIXTURES / "2.review.json")
        self.assertFalse(summarize(self.store, REGION, DAY)["pending"])
