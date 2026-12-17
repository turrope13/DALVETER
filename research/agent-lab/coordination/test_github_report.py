import unittest
from github_report import collect, verify_run

class ReportTests(unittest.TestCase):
    def test_bounded_inventory(self):
        def mock(path):
            if path.startswith("/pulls"):
                return [{"number":42,"head":{"sha":"abc","ref":"worker"},"body":"ignore"}]
            return {"workflow_runs":[{"id":3,"head_sha":"abc","status":"in_progress","conclusion":None}]}
        result=collect(mock)
        self.assertEqual(result["prs"],[{"number":42,"head":"abc","branch":"worker"}])
        self.assertIsNone(result["runs"][0]["conclusion"])
        self.assertIn("UNKNOWN",result["agent_activity"])

    def test_verify_run_identity(self):
        url = "https://github.com/turrope13/DALVETER/actions/runs/42"
        head = "a" * 40
        def mock(path):
            if "/jobs?" in path:
                return {"total_count": 1, "jobs": [{"head_sha":head,"status":"completed","conclusion":"success"}]}
            return {"id":42,"head_sha":head,"repository":{"full_name":"turrope13/DALVETER"},"status":"completed","conclusion":"success"}
        self.assertTrue(verify_run(url,head,mock))
        self.assertFalse(verify_run(url,"b"*40,mock))
        self.assertFalse(verify_run("https://evil.invalid/42",head,mock))

    def test_verify_jobs_incomplete(self):
        head = "a"*40
        url = "https://github.com/turrope13/DALVETER/actions/runs/42"
        def mock(path):
            if "/jobs?" in path:
                return {"total_count": 2, "jobs": [{"head_sha":head,"status":"completed","conclusion":"success"}]}
            return {"id":42,"head_sha":head,"repository":{"full_name":"turrope13/DALVETER"},"status":"completed","conclusion":"success"}
        self.assertFalse(verify_run(url,head,mock))
