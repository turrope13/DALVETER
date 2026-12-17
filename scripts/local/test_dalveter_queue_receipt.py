from dataclasses import replace
from pathlib import Path
import sqlite3
import subprocess
import tempfile
import unittest

import dalveter_lane_reservation as lane
import dalveter_queue_receipt as queue


class QueueReceiptTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        self.repo = root / "synthetic-checkout"
        self.repo.mkdir()
        self.lanes = root / "lanes.sqlite"
        self.receipts = root / "receipts.sqlite"
        self.git("init", "-q")
        self.git("config", "user.name", "Synthetic")
        self.git("config", "user.email", "fixture@example.invalid")
        self.base = self.commit("src/item.txt", "original")
        lane.reserve(self.repo, self.lanes, "test-1", self.base, ["src"], ["src"])
        self.candidate = self.commit("src/item.txt", "new")
        self.branch = queue.accepted_branch("test-1")
        self.git("branch", self.branch, self.candidate)
        self.evidence = queue.SourceOnlyEvidence(self.candidate, 123, 456)
        self.quota = queue.ManualQuota("example-free", 1_001, 41, True, False)

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.repo), *args]).decode().strip()

    def commit(self, name, contents):
        p = self.repo / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(contents, encoding="ascii")
        self.git("add", "--", name)
        self.git("commit", "-qm", "synthetic")
        return self.git("rev-parse", "HEAD")

    def save(self, **overrides):
        args = dict(task="test-1", verified_base=self.base, source=self.candidate, status="accepted",
                    evidence=self.evidence, allowed_providers={"example-free"}, quota=self.quota, now_unix=1_002)
        args.update(overrides)
        return queue.record_receipt(self.repo, self.lanes, self.receipts, **args)

    def test_exact_receipt_is_idempotent_and_contains_no_quota_or_paths(self):
        value = self.save()
        self.assertEqual(value, self.save())
        self.assertEqual(value, {
            "task": "test-1", "verified_base": self.base, "source": self.candidate,
            "accepted_branch": self.branch, "status": "accepted",
            "evidence": {"kind": "operator-source-only", "run": 123, "job": 456},
        })
        with sqlite3.connect(self.receipts) as conn:
            rows = conn.execute("SELECT payload FROM receipt").fetchall()
        self.assertEqual(1, len(rows))
        self.assertNotIn("example-free", rows[0][0])
        self.assertFalse(bool(self.git("status", "--porcelain")))

    def test_acceptance_rejects_mutation_but_keeps_first_receipt(self):
        first = self.save()
        with self.assertRaises(queue.ReceiptError):
            self.save(evidence=replace(self.evidence, job_id=999))
        self.assertEqual(first, self.save())

    def test_explicit_terminal_rejection_cannot_later_be_replaced(self):
        self.assertIsNone(self.save(status="rejected", evidence=None)["accepted_branch"])
        with self.assertRaises(queue.ReceiptError):
            self.save()

    def test_quota_policy_fails_closed_without_creating_a_receipt(self):
        for bad in (None, replace(self.quota, provider="other"), replace(self.quota, observed_unix=1),
                    replace(self.quota, observed_unix=1_003), replace(self.quota, remaining_percent=10),
                    replace(self.quota, remaining_percent=101), replace(self.quota, remaining_percent=True),
                    replace(self.quota, paid_fallback=True), replace(self.quota, paid_fallback=None),
                    replace(self.quota, free_confirmed=1)):
            with self.subTest(bad=bad), self.assertRaises(queue.ReceiptError):
                self.save(quota=bad)
        with self.assertRaises(queue.ReceiptError):
            self.save(allowed_providers=set())
        self.assertFalse(self.receipts.exists())

    def test_branch_must_point_to_exact_source(self):
        self.git("branch", "-f", self.branch, self.base)
        with self.assertRaises(queue.ReceiptError):
            self.save()
        with sqlite3.connect(self.receipts) as conn:
            self.assertEqual(0, conn.execute("PRAGMA application_id").fetchone()[0])

    def test_numeric_evidence_must_bind_to_same_commit(self):
        for bad in (replace(self.evidence, source=self.base), replace(self.evidence, run_id=True),
                    replace(self.evidence, run_id=0), replace(self.evidence, job_id=-1),
                    replace(self.evidence, job_id="not a numeric ID")):
            with self.subTest(bad=bad), self.assertRaises(queue.ReceiptError):
                self.save(evidence=bad)
        self.assertFalse(self.receipts.exists())

    def test_existing_scope_guard_rejects_changes_outside_lane(self):
        invalid = self.commit("outside.txt", "not in scope")
        self.git("branch", "-f", self.branch, invalid)
        with self.assertRaises(lane.LaneError):
            self.save(source=invalid, evidence=replace(self.evidence, source=invalid))
        self.assertFalse(self.receipts.exists())
