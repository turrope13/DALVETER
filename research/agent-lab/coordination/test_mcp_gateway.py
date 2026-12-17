import io
import json
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from mcp_gateway import Gateway, config, client_config, serve, MAX_FRAME, READ_TOOLS
from orchestrator import Ledger


class GatewayTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / "ledger.sqlite"
        ledger = Ledger(self.path)
        ledger.seed([{"id": f"task{i}", "title": "Check field tools", "base": "a"*40,
                      "priority": 1, "files": [f"research/task{i}.md"],
                      "acceptance": "Review only", "depends": []} for i in range(3)])
        ledger.db.close()

    def gateway(self, agent=None, reserve=False):
        g = Gateway(self.path, agent, reserve)
        self.addCleanup(g.close)
        return g

    def grant(self, agent="gemini", remaining=50, slots=2):
        ledger = Ledger(self.path)
        ledger.attest(agent, remaining, slots, 1, "private-evidence-reference")
        ledger.db.close()

    def test_read_only(self):
        g = self.gateway()
        self.assertEqual(g.status()["mode"], "read_only")
        self.assertEqual(g.status()["counts"], {"queued": 3})
        self.assertEqual(g.status()["gateway_model_calls"], 0)
        self.assertEqual([t["name"] for t in g.tools()], list(READ_TOOLS))
        with self.assertRaises(sqlite3.OperationalError):
            g.db.execute("DELETE FROM tasks")
        with self.assertRaises(ValueError):
            g.call("reserve_tasks", {"limit": 1})

    def test_catalog_redacts_evidence(self):
        self.grant()
        c = self.gateway().catalog()
        self.assertNotIn("private-evidence-reference", json.dumps(c))
        self.assertEqual(c["providers"]["gemini"]["quota"]["state"], "OPERATOR_ATTESTED_MANUAL")
        self.assertEqual(c["providers"]["antigravity"]["quota"]["state"], "BLOCKED_UNAVAILABLE")
        self.assertEqual(c["providers"]["github-copilot-cli"]["model_calls"], "BLOCKED_UNVERIFIED")
        self.assertFalse(c["paid_fallback"])

    def test_missing_db_no_create(self):
        p = self.path.with_name("missing.sqlite")
        with self.assertRaises(FileNotFoundError):
            Gateway(p)
        self.assertFalse(p.exists())

    def test_disabled_provider(self):
        with self.assertRaises(ValueError):
            self.gateway("antigravity", True)

    def test_local_pilot_hold(self):
        self.grant("local-opencode")
        with self.assertRaises(ValueError):
            self.gateway("local-opencode", True)
        with self.assertRaises(ValueError):
            self.gateway("local-opencode").packet("task0")

    def test_unknown_quota(self):
        with self.assertRaises(ValueError):
            self.gateway("gemini", True).call("reserve_tasks", {"limit": 1})

    def test_reserve_and_packet(self):
        self.grant()
        g = self.gateway("gemini", True)
        result = g.call("reserve_tasks", {"limit": 10})
        self.assertEqual(result["reserved"], ["task0", "task1"])
        self.assertEqual(result["dispatch"], "MANUAL_REQUIRED")
        self.assertEqual(g.quota("gemini")["state"], "HOLD_SLOTS")
        self.assertEqual(g.packet("task0")["source_bytes"], 0)
        with self.assertRaises(ValueError):
            g.packet("task2")
        with self.assertRaises(ValueError):
            g.call("reserve_tasks", {"limit": 1})
        with self.assertRaises(ValueError):
            self.gateway("qwen").packet("task0")
        with self.assertRaises(ValueError):
            self.gateway().packet("task0")

    def test_invalid_quota_status_has_no_actionable_entitlement_or_raw_fields(self):
        self.grant()
        with sqlite3.connect(self.path) as db:
            db.execute("UPDATE quota SET remaining=101 WHERE agent='gemini'")
        g = self.gateway("gemini")
        self.assertEqual(g.quota("gemini"), {"state": "HOLD_INVALID"})
        self.assertEqual(g.status()["counts"], {"queued": 3})

    def test_invalid_persisted_quota_remains_held_in_packet_and_reservation(self):
        self.grant(slots=2)
        g = self.gateway("gemini", True)
        self.assertEqual(g.call("reserve_tasks", {"limit": 1})["reserved"], ["task0"])
        for remaining, slots, expiry in [
            (50, 11, "2099-01-01T00:00:00+00:00"),
            (50, 1, "2099-01-01T00:00:00"),
            (50, 1, "synthetic-invalid-clock"),
            ("synthetic-invalid-counter", 1, "2099-01-01T00:00:00+00:00"),
        ]:
            with self.subTest(remaining=remaining, slots=slots, expiry=expiry):
                with sqlite3.connect(self.path) as db:
                    db.execute("UPDATE quota SET remaining=?,slots=?,until=? WHERE agent='gemini'",
                               (remaining, slots, expiry))
                    old = db.execute("SELECT remaining,slots,until FROM quota WHERE agent='gemini'").fetchone()
                self.assertEqual(g.quota("gemini"), {"state": "HOLD_INVALID"})
                with self.assertRaisesRegex(ValueError, "HOLD: quota invalid"):
                    g.packet("task0")
                with self.assertRaisesRegex(ValueError, "HOLD: quota invalid"):
                    g.call("reserve_tasks", {"limit": 1})
                self.assertEqual(g.status()["counts"], {"assigned": 1, "queued": 2})
                with sqlite3.connect(self.path) as db:
                    self.assertEqual(db.execute("SELECT remaining,slots,until FROM quota WHERE agent='gemini'").fetchone(), old)

    def test_threshold(self):
        self.grant(remaining=10)
        g = self.gateway("gemini", True)
        self.assertEqual(g.quota("gemini")["state"], "HOLD_RESERVE")
        with self.assertRaises(ValueError):
            g.call("reserve_tasks", {"limit": 1})

    def test_stale(self):
        self.grant()
        with sqlite3.connect(self.path) as db:
            db.execute("UPDATE quota SET until='2000-01-01T00:00:00+00:00'")
        g = self.gateway("gemini", True)
        self.assertEqual(g.quota("gemini")["state"], "HOLD_STALE")
        with self.assertRaises(ValueError):
            g.call("reserve_tasks", {"limit": 1})

    def test_validation(self):
        self.grant()
        g = self.gateway("gemini", True)
        for args in ({"limit": True}, {"limit": 11}, {"limit": 1, "agent": "qwen"}, {}):
            with self.assertRaises(ValueError):
                g.call("reserve_tasks", args)
        for name in ("shell", "attest", "accept", "submit", "read_file"):
            with self.assertRaises(ValueError):
                g.call(name, {})
        self.assertEqual(g.status()["counts"], {"queued": 3})

    def test_protocol(self):
        g = self.gateway()
        def req(method, params=None, id=1):
            return g.handle({"jsonrpc":"2.0", "id":id, "method":method, "params":params or {}})
        self.assertEqual(req("tools/list")["error"]["code"], -32002)
        self.assertEqual(req("initialize", {"protocolVersion":"2025-03-26"})["result"]["protocolVersion"], "2025-03-26")
        self.assertIsNone(g.handle({"jsonrpc":"2.0","method":"notifications/initialized"}))
        self.assertEqual(len(req("tools/list")["result"]["tools"]), 3)
        self.assertTrue(req("tools/call", {"name":"shell"})["result"]["isError"])
        self.assertEqual(req("not-a-method")["error"]["code"], -32601)

    def test_bad_json_and_frame_cap(self):
        g = self.gateway()
        out = io.BytesIO()
        serve(g, io.BytesIO(b"not-json\n" + b"x"*(MAX_FRAME+1) + b"\n"), out)
        responses = out.getvalue().splitlines()
        self.assertEqual(len(responses), 1)
        self.assertEqual(json.loads(responses[0])["error"]["code"], -32700)

    def test_client_configs(self):
        for client, agent in (("copilot", "github-copilot-cli"), ("gemini", "gemini"),
                              ("qwen", "qwen-code"), ("opencode", "local-opencode")):
            fragment = client_config(self.path, client)
            data = json.dumps(fragment)
            self.assertIn(agent, data)
            self.assertNotIn("--allow-reserve", data)
            self.assertNotIn("API_KEY", data)
        with self.assertRaises(ValueError):
            client_config(self.path, "gemini", "qwen")
        with self.assertRaises(ValueError):
            client_config(self.path, "antigravity")

    def test_real_stdio_copilot_config(self):
        server = config(self.path)["mcpServers"]["dalveter-lab"]
        frames = [
            {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25","capabilities":{},"clientInfo":{"name":"offline-test","version":"1"}}},
            {"jsonrpc":"2.0","method":"notifications/initialized"},
            {"jsonrpc":"2.0","id":2,"method":"tools/list"},
            {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"lab_status","arguments":{}}},
            {"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"provider_catalog","arguments":{}}}]
        result = subprocess.run([server["command"], *server["args"]],
                                input="".join(json.dumps(f)+"\n" for f in frames), text=True,
                                capture_output=True, timeout=10, check=True)
        self.assertEqual(result.stderr, "")
        responses = [json.loads(line) for line in result.stdout.splitlines()]
        self.assertEqual([r["id"] for r in responses], [1, 2, 3, 4])
        self.assertEqual(responses[0]["result"]["serverInfo"]["name"], "dalveter-ai-mcp-gateway")
        self.assertEqual(json.loads(responses[2]["result"]["content"][0]["text"])["counts"]["queued"], 3)
        self.assertEqual(json.loads(responses[3]["result"]["content"][0]["text"])["budget_rub"], 0)


if __name__ == "__main__":
    unittest.main()
