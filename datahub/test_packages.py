import json
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives.asymmetric import ec
from .demo import DAY, URL, fixture, run
from .editorial import queue, decide
from .model import alerts, decision, validate, reconcile, FIELDS, SCHEMA, fields
from .packages import SIGN, build, verify, apply, current, rollback, encode, MAX_BYTES


class Editorial(unittest.TestCase):
    def test_all_types(self):
        self.assertEqual(json.loads(Path(__file__).with_name("record-v1.schema.json").read_text()), SCHEMA)
        for cat in FIELDS:
            values = {k: spec.get("enum", [URL if spec.get("format") == "uri" else
                        "0"*64 if k == "sha256" else "test"])[0] for k, spec in fields(cat).items()}
            if cat == "directory_price":
                values.update(amount="1.00", quoted_on=DAY)
            row = fixture(category=cat, values=values)
            with self.assertRaises(ValueError):
                validate(dict(row, origin={}))
            if cat == "fishing":
                values["sector"] = "all"
                with self.assertRaises(ValueError):
                    validate(row)

    def test_manual(self):
        row, diff, fingerprint = queue(fixture(version=2), fixture())
        self.assertEqual(diff["version"], {"from": 1, "to": 2})
        self.assertEqual(decision(row, DAY), "review")
        for r, evidence in [(row, None), (dict(row, document="changed"), fixture()["review"])]:
            with self.assertRaises(ValueError):
                decide(r, fingerprint, "cancelled", evidence)
        self.assertEqual(decide(row, fingerprint, "confirmed", fixture()["review"]), fixture(version=2))

    def test_dates(self):
        self.assertEqual(decision(dict(fixture(), effective="2026-03-01"), DAY), "future")
        self.assertEqual(decision(fixture(), "2027-01-16"), "stale")
        self.assertEqual(decision(dict(fixture(), ends=DAY), "2026-01-16"), "stale")
        for change in (dict(checked="2026-02-29"), dict(region="unmapped"), dict(source="file:///tmp"),
                       dict(schema=2), dict(ends="2025-01-01"), dict(version=True)):
            with self.assertRaises(ValueError):
                validate(dict(fixture(), **change))

    def test_alerts(self):
        row = fixture(category="news", values=dict(headline="test", summary="a", issuer="test", importance="important"))
        def notify(rows, region="RU-TOM", consent=True, old=None):
            return alerts(old or {}, rows, region, consent, DAY)
        self.assertEqual(notify([row, row]), [row["id"]])
        self.assertFalse(notify([row], consent=False))
        self.assertFalse(notify([row], region="RU"))
        self.assertFalse(notify([dict(row, status="review")]))
        self.assertFalse(notify([dict(row, version=2)], old={row["id"]: row}))
        self.assertFalse(notify([dict(row, effective="2027-01-01")]))
        other = dict(row, source=URL+"/other", values=dict(row["values"], summary="b"))
        self.assertFalse(notify([row, other]))
        self.assertEqual({x["status"] for x in reconcile([row, other])}, {"conflict"})


class Packages(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.db = Path(tmp.name)/"store"
        self.key = ec.generate_private_key(ec.SECP256R1())
        self.public = self.key.public_key()
        self.first = self.pack([fixture()])

    def pack(self, rows, version=1, base=0):
        return build(rows, version, base, DAY, lambda data: self.key.sign(data, SIGN))

    def install(self, parts, **kwargs):
        return apply(self.db, parts, self.public, DAY, **kwargs)

    def test_interrupt_and_rollback(self):
        self.install(self.first)
        original = current(self.db)
        second = self.pack([fixture(version=2)], 2, 1)
        def interrupt():
            raise InterruptedError()
        with self.assertRaises(InterruptedError):
            self.install(second, before_commit=interrupt)
        self.assertEqual(current(self.db), original)
        self.install(second)
        rollback(self.db)
        self.assertEqual(current(self.db), original)
        with self.assertRaises(ValueError):
            self.install(second)

    def test_omission_replay_conflict(self):
        self.install(self.first)
        for packet in [self.first, self.pack([fixture("other")], 2), self.pack([fixture(title="changed")], 2),
                       self.pack([fixture(version=2)], 4, 3), self.pack([dict(fixture("other"), status="cancelled")], 2, 1)]:
            with self.assertRaises(ValueError):
                self.install(packet)
            self.assertEqual(current(self.db)[0], 1)
        self.assertEqual(self.install(self.pack([fixture()], 2)), [])

    def test_no_unsigned_or_incompatible(self):
        with self.assertRaises(InvalidSignature):
            verify(self.first, ec.generate_private_key(ec.SECP256R1()).public_key(), DAY)
        raw = encode(dict(json.loads(self.first["manifest.json"]), schema=2))
        for edit in [{"manifest.json": raw, "signature.der": self.key.sign(raw, SIGN)},
                     {"payload.json": b"[]"}, {"payload.json": b"x"*(MAX_BYTES+1)}, {"extra.exe": b"x"}]:
            with self.assertRaises(ValueError):
                self.install({**self.first, **edit})
        with self.assertRaises(ValueError):
            verify(self.first, self.public, "2028-01-01")

    def test_block_unreviewed(self):
        for rows in [[fixture(), fixture()], [dict(fixture(), status="review")],
                     [dict(fixture(), effective="2026-02-01")], [dict(fixture(), review=None)]]:
            with self.assertRaises(ValueError):
                self.pack(rows)

    def test_end_to_end(self):
        with TemporaryDirectory() as tmp:
            results = run(Path(tmp))
            self.assertEqual(results[-1]["collection"], "incomplete")
            self.assertEqual(results[-1]["approved"][0]["status"], "cancelled")
            self.assertEqual(results[1]["approved"][0]["before"], 1)


class Inbox(unittest.TestCase):
    def test_repeat_and_disconnect(self):
        from .watch import scan
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            def status():
                return next(scan(root, root/"state"))["status"]
            path = root/"law.csv"
            path.write_text("id,name\n1,example\n")
            self.assertEqual(status(), "updated")
            self.assertEqual(status(), "unchanged")
            path.rename(root/"hold")
            self.assertEqual(status(), "no_local_file")
            (root/"hold").rename(path)
            self.assertEqual(status(), "unchanged")
