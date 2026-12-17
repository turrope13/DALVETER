import unittest

from markdown_dashboard import render


class DashboardTests(unittest.TestCase):
    def test_projects_fixed_columns_without_raw_fields(self):
        data = {
            "time": "2026-12-17T08:00:00+00:00",
            "prs": [{"number": 220, "head": "a" * 40, "branch": "private-secret-branch"}],
            "runs": [{"id": 99, "head": "b" * 40, "status": "completed", "conclusion": "success"}],
            "agent_activity": "Agent active; quota 100%; bill elsewhere",
        }
        markdown = render(data, [{"id": "LAB-001", "title": "https://private.invalid/path"}])
        for item in ("/pull/220", "/actions/runs/99", "SUCCESS", "LAB-001", "NOT_RUN", "UNKNOWN",
                     "/pull/219", "/actions/runs/49993016014"):
            self.assertIn(item, markdown)
        for item in ("private-secret-branch", "private.invalid", "quota 100%", "Agent active"):
            self.assertNotIn(item, markdown)

    def test_malformed_fields_never_become_links_or_claims(self):
        secret = "https://private.invalid/secret"
        data = {"time": secret, "prs": [{"number": True, "head": secret}],
                "runs": [{"id": 77, "head": "c" * 40, "status": "in_progress",
                          "conclusion": "success"}, {"id": 88, "head": secret, "status": secret}]}
        markdown = render(data, [{"id": secret}, {"id": "LAB-002", "state": "accepted"}])
        self.assertIn("IN_PROGRESS | UNKNOWN", markdown)
        self.assertIn("LAB-002 | NOT_RUN", markdown)
        for item in ("private.invalid", "/pull/1", "/actions/runs/88", "SUCCESS"):
            self.assertNotIn(item, markdown)

    def test_unavailable_is_distinct_from_empty_inventory(self):
        self.assertIn("BLOCKED", render(None, []))
        self.assertNotIn("BLOCKED", render({"prs": [], "runs": []}, []))

    def test_projection_uses_admin_state_not_execution_or_provider_claim(self):
        ledger = {"tasks": [{"id": "LAB-001", "state": "assigned", "agent": "private-agent"},
                            {"id": "LAB-002", "state": "accepted"},
                            {"id": "LAB-003", "state": "UNRECOGNIZED"}],
                  "providers": {"private": {"remaining": 99}}}
        markdown = render({"prs": [], "runs": []}, [], ledger)
        self.assertIn("LAB-001 | ASSIGNED", markdown)
        self.assertIn("LAB-002 | ACCEPTED", markdown)
        self.assertIn("LAB-003 | UNKNOWN", markdown)
        self.assertNotIn("private-agent", markdown)
        self.assertNotIn("remaining 99", markdown)

    def test_deterministic_caps_and_duplicate_ids(self):
        prs = [{"number": n, "head": "a" * 40} for n in range(1, 35)]
        data = {"prs": prs, "runs": []}
        plan = [{"id": "LAB-002"}, {"id": "LAB-001"}, {"id": "LAB-002"}]
        markdown = render(data, plan)
        self.assertEqual(render(data, list(reversed(plan))), markdown)
        self.assertEqual(1, markdown.count("LAB-002 |"))
        self.assertIn("/pull/30)", markdown)
        self.assertNotIn("/pull/31)", markdown)
