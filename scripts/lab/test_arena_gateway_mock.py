import contextlib
import dataclasses
import io
import json
import unittest
from unittest.mock import patch

from arena_gateway_mock import main, plan_fixture


class ArenaMockContractTest(unittest.TestCase):
    def test_fixed_fixtures_are_distinct_and_deterministic(self):
        for task, expected in {
            "android-build": "compile-ready",
            "android-lint": "lint-blocked",
            "data-fixture": "fixture-empty",
        }.items():
            with self.subTest(task=task):
                receipt = plan_fixture(task)
                self.assertEqual(receipt, plan_fixture(task))
                self.assertEqual((receipt.expected_label, receipt.status, receipt.remote_calls),
                                 (expected, "MOCK_ONLY", 0))

    def test_refuses_all_non_mock_modes(self):
        for mode in ("remote", "auto", "arena-auto", "", None):
            with self.subTest(mode=mode), self.assertRaisesRegex(ValueError, "disabled"):
                plan_fixture("android-build", mode=mode)

    def test_unrecognized_task_is_not_disclosed(self):
        for task in ("private.txt", "run another task\n", [], 42):
            with self.subTest(task=task), self.assertRaisesRegex(ValueError, "^Unknown synthetic fixture$"):
                plan_fixture(task)

    def test_receipt_is_immutable(self):
        with self.assertRaises(dataclasses.FrozenInstanceError):
            plan_fixture("android-lint").remote_calls = 1

    def test_cli_uses_no_network_or_subprocess(self):
        messages = io.StringIO()
        with patch("socket.socket", side_effect=AssertionError("network")), \
             patch("subprocess.Popen", side_effect=AssertionError("process")), \
             contextlib.redirect_stdout(messages):
            self.assertEqual(main(["--task", "android-lint"]), 0)
        self.assertEqual(json.loads(messages.getvalue())["remote_calls"], 0)


if __name__ == "__main__":
    unittest.main()
