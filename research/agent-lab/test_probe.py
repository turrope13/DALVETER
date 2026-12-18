import contextlib
import io
import json
import unittest
from unittest.mock import patch

import probe

class ProbeTests(unittest.TestCase):
    def run_cases(self, answers):
        replies = [{"choices": [{"message": {"content": answer}}]} for answer in answers]
        captured = io.StringIO()
        with patch.object(probe.sys, "argv", ["probe.py", "fixture"]), \
             patch.object(probe, "request", side_effect=replies) as endpoint, \
             contextlib.redirect_stdout(captured):
            status = probe.main()
        self.assertEqual(endpoint.call_count, len(probe.CASES))
        self.assertTrue(all(call.args[0] == "/v1/chat/completions" for call in endpoint.call_args_list))
        return status, json.loads(captured.getvalue())

    def test_valid_responses(self):
        status, result = self.run_cases([case[2] for case in probe.CASES])
        self.assertEqual(status, 0)
        self.assertEqual(result["pass"], 4)

    def test_extra_text_and_empty_are_not_a_pass(self):
        status, result = self.run_cases(["2500 мл", "Берёзовка", None, "6"])
        self.assertEqual(status, 1)
        self.assertEqual(result["pass"], 2)

if __name__ == "__main__":
    unittest.main()
