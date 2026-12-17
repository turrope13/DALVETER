import concurrent.futures
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import dalveter_lane_reservation as lane


class LaneTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.repo = self.root / "checkout"
        self.db = self.root / "lanes.sqlite"
        self.repo.mkdir()
        self.git("init", "-q")
        self.git("config", "user.email", "synthetic@example.invalid")
        self.git("config", "user.name", "Synthetic")
        self.base = self.commit({"app/map/Route.kt": "before", "app/maps/Other.kt": "keep"})
        self.approved = ["app", "scripts/local"]

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.repo), *args]).decode().strip()

    def commit(self, files):
        for file, value in files.items():
            p = self.repo / file
            p.parent.mkdir(parents=True, exist_ok=True)
            if value is None:
                p.unlink()
            else:
                p.write_text(value, encoding="ascii")
        self.git("add", "-A")
        self.git("commit", "-qm", "synthetic fixture")
        return self.git("rev-parse", "HEAD")

    def reserve(self, task="offline-1", paths=("app/map",), base=None, approved=None):
        return lane.reserve(self.repo, self.db, task, base if base is not None else self.base,
                            self.approved if approved is None else approved, paths)

    def verify(self, candidate, task="offline-1", base=None):
        return lane.verify(self.repo, self.db, task, base if base is not None else self.base, candidate)

    def test_verify_committed_diff_not_working_tree(self):
        self.reserve()
        head = self.commit({"app/map/Route.kt": "changed"})
        (self.repo / "app/maps/Other.kt").write_text("not committed", encoding="ascii")
        self.assertEqual(self.verify(head), ["app/map/Route.kt"])
        self.assertEqual(self.git("rev-parse", "HEAD"), head)

    def test_collision_in_both_directions_and_disjoint_sibling(self):
        self.reserve(paths=["app/map/Route.kt"])
        for path in ["app/map/Route.kt", "app/map", "app/MAP", "app/map/Route.kt/child"]:
            with self.subTest(path=path), self.assertRaises(lane.LaneError):
                self.reserve("second-1", [path])
        self.reserve("second-1", ["app/maps"])
        self.assertEqual(self.verify(self.commit({"app/maps/Other.kt": "changed"}), "second-1"), ["app/maps/Other.kt"])

    def test_exact_replay_is_idempotent_and_task_changes_fail(self):
        self.assertEqual(self.reserve(), self.reserve())
        with self.assertRaises(lane.LaneError):
            self.reserve(paths=["app/maps"])

    def test_unsafe_prefixes_and_aliases_fail_closed(self):
        for path in ["", "app/", "/app/map", "../app", "app//map", "app/../scripts", "app/.git/config",
                     "app/Map ", "app/map\\test", "app/map:ADS", "app/COM1", "app/тест", "App/map"]:
            with self.subTest(path=path), self.assertRaises(lane.LaneError):
                self.reserve(paths=[path])
        with self.assertRaises(lane.LaneError):
            self.reserve(paths=["app/map", "app/MAP/other"])
        with self.assertRaises(lane.LaneError):
            self.reserve(approved=["app", "APP"])
        self.assertFalse(self.db.exists())

    def test_approvals_are_component_boundaries(self):
        with self.assertRaises(lane.LaneError):
            self.reserve(paths=["app/maps"], approved=["app/map"])

    def test_reject_bad_task_and_unverified_shas(self):
        for task in ["--flags", "Bad Task", "offline/1", "OFFLINE"]:
            with self.subTest(task=task), self.assertRaises(lane.LaneError):
                self.reserve(task)
        blob = self.git("rev-parse", "HEAD:app/map/Route.kt")
        for invalid in ["HEAD", self.base[:12], "f" * 40, blob]:
            with self.subTest(base=invalid), self.assertRaises(lane.LaneError):
                self.reserve(base=invalid)
        self.assertFalse(self.db.exists())

    def test_verify_rejects_unowned_paths_and_rename_escape(self):
        self.reserve()
        head = self.commit({"app/map/Route.kt": None, "app/maps/Moved.kt": "before"})
        with self.assertRaises(lane.LaneError):
            self.verify(head)
        with self.assertRaises(lane.LaneError):
            self.verify(head, "unregistered-1")

    def test_candidate_case_mismatch_and_symlink_are_denied(self):
        self.reserve()
        head = self.commit({"app/Map/New.kt": "wrong case"})
        with self.assertRaises(lane.LaneError):
            self.verify(head)
        self.git("reset", "--hard", self.base)
        (self.repo / "app/map/Alias.kt").symlink_to("Route.kt")
        self.git("add", "-A")
        self.git("commit", "-qm", "fixture symlink")
        with self.assertRaises(lane.LaneError):
            self.verify(self.git("rev-parse", "HEAD"))

    def test_candidate_cannot_create_case_alias_of_unchanged_baseline_file(self):
        self.reserve()
        head = self.commit({"app/map/route.kt": "different"})
        with self.assertRaises(lane.LaneError):
            self.verify(head)

    def test_reservation_must_match_existing_path_case(self):
        with self.assertRaises(lane.LaneError):
            self.reserve(paths=["app/Map"])

    def test_requires_correct_reserved_baseline_and_ancestry(self):
        self.reserve()
        head = self.commit({"app/map/Route.kt": "one"})
        with self.assertRaises(lane.LaneError):
            self.verify(head, base=head)
        self.git("checkout", "--orphan", "unrelated")
        other = self.commit({"app/map/Route.kt": "independent root"})
        with self.assertRaises(lane.LaneError):
            self.verify(other)

    def test_ledger_rejects_checkout_and_symlink(self):
        with self.assertRaises(lane.LaneError):
            lane.reserve(self.repo, self.repo / "ledger.sqlite", "offline-1", self.base, self.approved, ["app/map"])
        outside = self.root / "existing"
        outside.touch()
        self.db.symlink_to(outside)
        with self.assertRaises(lane.LaneError):
            self.reserve()
        self.assertEqual(outside.stat().st_size, 0)

    def test_concurrent_overlap_only_one_succeeds(self):
        def compete(task):
            try:
                self.reserve(task)
                return True
            except lane.LaneError:
                return False
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            self.assertEqual(sorted(pool.map(compete, ["one-1", "two-1"])), [False, True])

    def test_cli_reserve_and_verify_return_machine_readable_paths(self):
        head = self.commit({"app/map/Route.kt": "updated"})
        common = ["--repo", str(self.repo), "--ledger", str(self.db), "--task", "cli-1",
                  "--verified-base", self.base]
        command = [os.sys.executable, "-B", str(Path(lane.__file__))]
        create = subprocess.run([*command, "reserve", *common, "--approved-prefix", "app",
                                 "--path", "app/map"], check=True, capture_output=True)
        self.assertIn(b'"paths": ["app/map"]', create.stdout)
        check = subprocess.run([*command, "verify", *common, "--candidate", head],
                               check=True, capture_output=True)
        self.assertIn(b'"paths": ["app/map/Route.kt"]', check.stdout)
        self.assertEqual(self.git("status", "--porcelain"), "")

    def test_git_environment_cannot_redirect_checkout(self):
        with patch.dict(os.environ, {"GIT_DIR": "/does-not-exist", "GIT_WORK_TREE": "/does-not-exist"}):
            self.reserve()
        self.assertEqual(self.verify(self.base), [])


if __name__ == "__main__":
    unittest.main()
