import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from orchestrator import Ledger
from recovery_report import report


class RecoveryTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.path = Path(self.tmp.name) / "ledger.sqlite"
        self.ledger = Ledger(self.path)

    def tearDown(self):
        self.ledger.db.close()
        self.tmp.cleanup()

    def task(self, identifier, state, assignee="gemini"):
        self.ledger.db.execute("INSERT INTO tasks VALUES (?,?,?,?,?,?,?,?,?)", (
            identifier, "private_spec", 1, state, assignee, "private_timestamp",
            "private_result", "private_review", "private_evidence",
        ))

    def cli(self, path):
        command = Path(__file__).with_name("recovery_report.py")
        return subprocess.run([sys.executable, "-B", str(command), "--db", str(path)],
                              capture_output=True, text=True, check=False)

    def test_each_active_phase_stays_held_and_output_is_deterministic(self):
        for task, state in [
            ("d", "reviewed"), ("b", "blocked"), ("a", "assigned"), ("c", "submitted"),
            ("pending", "queued"), ("done", "accepted"),
        ]:
            self.task(task, state)
        first = report(self.path)
        self.assertEqual(first, report(self.path))
        self.assertEqual([t["id"] for t in first["tasks"]], ["a", "b", "c", "d"])
        self.assertEqual([t["next_step"] for t in first["tasks"]], [
            "CONFIRM_OLD_WORKER_STOPPED", "INSPECT_BLOCKER_IN_PRIVATE_LEDGER",
            "REVIEW_EXACT_SUBMITTED_HEAD", "VERIFY_EXACT_ACCEPTANCE_EVIDENCE",
        ])
        for row in first["tasks"]:
            self.assertEqual(row["disposition"], "HOLD")
            self.assertEqual(row["termination"], "NOT_PROVEN")
            self.assertEqual(row["branch_hint"], "agent/" + row["id"])
            self.assertEqual(row["branch_hint_status"], "UNVERIFIED")
        self.assertIs(first["truncated"], False)

    def test_cli_is_read_only_and_does_not_expose_private_fields(self):
        self.task("safe", "blocked")
        self.ledger.db.execute("INSERT INTO quota VALUES (?,?,?,?,?)",
                               ("gemini", 90, 1, "2099-01-01", "private_quota"))
        self.ledger.event("safe", "reset", "https://private.invalid/token")
        history = tuple(self.ledger.db.iterdump())
        before = self.path.read_bytes()
        out = self.cli(self.path)
        self.assertEqual(out.returncode, 0, out.stderr)
        self.assertEqual(json.loads(out.stdout), report(self.path))
        self.assertNotIn("private_", out.stdout)
        self.assertNotIn("private.invalid", out.stdout)
        self.assertEqual(tuple(self.ledger.db.iterdump()), history)
        self.assertEqual(self.path.read_bytes(), before)

    def test_report_keeps_existing_scope_lock_and_quota_intact(self):
        self.ledger.attest("gemini", 90, 2, 1, "synthetic")
        self.ledger.attest("qwen", 90, 2, 1, "synthetic")
        def spec(identifier, file):
            return {"id": identifier, "title": "fixture", "priority": 1, "base": "a" * 40,
                    "files": [file], "acceptance": "fixture", "depends": []}
        self.ledger.add(spec("old", "app/src/test"))
        self.ledger.add(spec("new", "app/src/test/Fixture.kt"))
        self.assertEqual(self.ledger.claim("gemini")["id"], "new")
        first_quota = self.ledger.report()["providers"]["qwen"]["quota"]
        self.assertEqual(report(self.path)["tasks"][0]["id"], "new")
        self.assertIsNone(self.ledger.claim("qwen"))
        self.assertEqual(self.ledger.report()["providers"]["qwen"]["quota"], first_quota)
        self.assertEqual(self.ledger.row("new")["state"], "assigned")

    def test_missing_and_invalid_paths_fail_without_creation_or_details(self):
        missing = self.path.with_name("private_missing.sqlite")
        result = self.cli(missing)
        self.assertEqual(result.returncode, 1)
        self.assertFalse(missing.exists())
        self.assertNotIn("private_missing", result.stderr)
        bad = self.path.with_name("private_bad.sqlite")
        bad.write_bytes(b"not a sqlite database")
        invalid = self.cli(bad)
        self.assertEqual(invalid.returncode, 1)
        self.assertEqual(bad.read_bytes(), b"not a sqlite database")
        self.assertNotIn("private_bad", invalid.stderr)

    def test_invalid_stored_identifiers_are_redacted_and_output_capped(self):
        self.task("https://private.invalid/token", "assigned", assignee="private_metadata")
        self.task("A", "assigned", assignee="private_unknown_agent")
        for i in range(50):
            self.task(f"z{i:02}", "assigned")
        out = report(self.path)
        self.assertEqual(len(out["tasks"]), 48)
        self.assertTrue(out["truncated"])
        redacted = next(t for t in out["tasks"] if t["id"] is None)
        unknown = next(t for t in out["tasks"] if t["id"] == "A")
        self.assertIsNone(redacted["branch_hint"])
        self.assertIsNone(unknown["assignee"])
        self.assertNotIn("private", json.dumps(out))
