import csv
import tempfile
import unittest
from pathlib import Path
from .kurgan import scan, resolve, history, URL, REGION

ROOT = Path(__file__).resolve().parent
SAMPLE = ROOT / "examples/kurgan/reference.html"
TRAINING = SAMPLE.with_name("training.html")
DAY = "2026-12-30"


class Kurgan(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def accepted(self):
        item = scan(self.root, SAMPLE, DAY)
        return resolve(self.root, item["fingerprint"], "linked", "edit-1")

    def test_reference_only(self):
        result = self.accepted()
        self.assertEqual(result["redistribution"], "HOLD")
        self.assertIsNone(result["effective"])
        self.assertIsNone(result["ends"])
        self.assertEqual(result["retained"]["source"], URL)
        self.assertEqual(result["retained"]["region"], REGION)
        self.assertEqual(result["retained"]["category"], "news")
        self.assertEqual(scan(self.root, SAMPLE, DAY)["state"], "unchanged")
        with ROOT.parent.joinpath("SOURCE_MATRIX.csv").open() as source:
            rows = list(csv.DictReader(source))
        self.assertEqual([r["url"] for r in rows if r["selected"] == "true"], [URL])
        self.assertTrue(all(r["decision"] == "HOLD" for r in rows))

    def test_duplicate_and_replay(self):
        first = scan(self.root, SAMPLE, DAY)
        again = scan(self.root, SAMPLE, DAY)
        self.assertTrue(again["duplicate"])
        self.assertEqual(first["fingerprint"], again["fingerprint"])
        self.assertEqual(len(history(self.root)), 1)
        resolve(self.root, first["fingerprint"], "linked", "edit-1")
        with self.assertRaises(ValueError):
            resolve(self.root, first["fingerprint"], "linked", "edit-2")

    def test_training_cannot_replace_reference(self):
        old = self.accepted()
        pending = scan(self.root, TRAINING, DAY)
        self.assertEqual(set(pending["changes"]), {"title", "published"})
        self.assertEqual(pending["deferred"], 1)
        for action in ("linked", "confirmed", "cancelled"):
            with self.assertRaises(ValueError):
                resolve(self.root, pending["fingerprint"], action, "edit-2")
        result = resolve(self.root, pending["fingerprint"], "rejected", "edit-2")
        self.assertEqual(old["retained"], result["retained"])
        self.assertEqual([r["state"] for r in history(self.root)], ["review", "linked", "review", "rejected"])

    def test_scope_and_interruption(self):
        old = self.accepted()
        moved = scan(self.root, SAMPLE, DAY, "RU-TOM")
        self.assertEqual(moved["state"], "scope")
        self.assertEqual(moved["changes"]["region"], {"from": REGION, "to": "RU-TOM"})
        pending = scan(self.root, TRAINING, DAY)
        absent = scan(self.root, self.root / "missing", DAY)
        self.assertEqual(absent["state"], "unavailable")
        self.assertEqual(absent["retained"], old["retained"])
        with self.assertRaises(ValueError):
            resolve(self.root, pending["fingerprint"], "rejected", "edit-3")

    def test_ambiguity_and_bad_markup(self):
        text = SAMPLE.read_text()
        old = self.accepted()
        path = self.root / "header"
        for html, expected in [(text * 2, "conflict"), (text.replace("22.12", "31.12"), "future"),
                               (text.replace("22.12", "21.12"), "older"),
                               (text.replace("22.12", "31.02"), "invalid"),
                               (text.replace("охоты", "охоты!", 1), "conflict"),
                               (text.replace("охоты", "охоты!"), "conflict"),
                               (text.replace("news-item-date", "date"), "invalid"),
                               ("x"*65537, "invalid"), ("", "invalid")]:
            path.write_text(html)
            result = scan(self.root, path, DAY)
            self.assertEqual(result["state"], expected)
            self.assertEqual(old["retained"], result["retained"])

    def test_body_not_stored(self):
        source = self.root / "excerpt"
        source.write_text(SAMPLE.read_text().replace("</body>", "<p>OMIT-BODY</p></body>"))
        self.assertEqual(scan(self.root, source, DAY)["state"], "review")
        for db in self.root.glob("*.sqlite*"):
            self.assertNotIn(b"OMIT-BODY", db.read_bytes())
