#!/usr/bin/env python3
"""DALVETER local stdio MCP gateway. No model calls, remote transport or shell."""
import argparse
import json
import sqlite3
import sys
from pathlib import Path

from orchestrator import AGENTS, ID, Ledger, provider_can_admit, utc
from datetime import datetime

VERSIONS = ("2025-11-25", "2025-06-18", "2025-03-26")
MAX_FRAME = 65536
MAX_PACKET = 24000
# Operator-only discovery commands; never executed by this process.
# No default model, authentication, paid fallback or prompt execution.
ADAPTERS = {
    "gemini": ("gemini", "https://geminicli.com/docs/", ["--help"]),
    "antigravity": ("agy", "https://antigravity.google/docs", ["usage", "--json"]),
    "local-opencode": ("opencode", "https://opencode.ai/docs/cli/commands", ["--help"]),
    "qwen-code": ("qwen", "https://qwenlm.github.io/qwen-code-docs/", ["--help"]),
    "github-copilot-cli": ("copilot", "https://docs.github.com/en/copilot/how-tos/copilot-cli/customize-copilot/add-mcp-servers", ["mcp", "list", "--json"]),
    "codex": ("codex", "https://developers.openai.com/codex/cli/", ["--help"]),
    "claude": ("claude", "https://code.claude.com/docs/en/cli-reference", ["--help"]),
}
READ_TOOLS = ("lab_status", "provider_catalog", "task_packet")
WRITE_TOOL = "reserve_tasks"


def compact(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"), allow_nan=False)


def need(condition, message):
    if not condition:
        raise ValueError(message)


def schema(properties=None, required=()):
    return {"type": "object", "properties": properties or {},
            "required": list(required), "additionalProperties": False}


def tool(name, description, inputs, read=True):
    return {"name": name, "description": description, "inputSchema": inputs,
            "annotations": {"readOnlyHint": read, "destructiveHint": False,
                            "openWorldHint": False, "idempotentHint": read}}


def eligible_reservation(agent):
    return agent in AGENTS and agent != "local-opencode" and provider_can_admit(AGENTS[agent])


def config(db, agent=None, reserve=False):
    args = [str(Path(__file__).resolve()), "--db", str(Path(db).resolve()), "serve"]
    if agent:
        args.extend(["--agent", agent])
    if reserve:
        need(eligible_reservation(agent), "Eligible bound agent required")
        args.append("--allow-reserve")
    return {"mcpServers": {"dalveter-lab": {
        "type": "local", "command": sys.executable, "args": args,
        "tools": list(READ_TOOLS) + ([WRITE_TOOL] if reserve else [])
    }}}


def client_config(db, client, agent=None):
    """Read-only MCP configuration fragments, not authentication or activation."""
    bindings = {"gemini": "gemini", "qwen": "qwen-code", "opencode": "local-opencode",
                "copilot": "github-copilot-cli"}
    need(client in bindings, "Unsupported MCP client")
    need(agent is None or agent == bindings[client], "Client cannot impersonate another provider")
    entry = config(db, agent or bindings[client])["mcpServers"]["dalveter-lab"]
    command, args = entry["command"], entry["args"]
    if client == "copilot":
        return {"mcpServers": {"dalveter-lab": entry}}
    if client == "opencode":
        return {"mcp": {"servers": {"dalveter-lab": {
            "type": "local", "command": [command, *args]}}}}
    return {"mcpServers": {"dalveter-lab": {"command": command, "args": args,
                                          "trust": False}}}


class Gateway:
    def __init__(self, db, agent=None, reserve=False):
        self.path = Path(db).resolve(strict=True)
        need(self.path.is_file(), "Existing ledger required")
        need(agent is None or agent in AGENTS, "Unknown bound agent")
        need(not reserve or eligible_reservation(agent), "Eligible bound agent required")
        self.agent = agent
        self.reserve = reserve
        self.db = sqlite3.connect(self.path.as_uri() + "?mode=ro", uri=True, timeout=5)
        self.db.row_factory = sqlite3.Row
        self.db.execute("PRAGMA query_only=ON")
        # Do not silently seed or create a database from an MCP client.
        for table in ("tasks", "quota"):
            self.db.execute("SELECT 1 FROM " + table + " LIMIT 1").fetchone()
        self.phase = "new"

    def close(self):
        self.db.close()

    def quota(self, agent):
        if not provider_can_admit(AGENTS[agent]):
            return {"state": "BLOCKED_UNAVAILABLE"}
        row = self.db.execute("SELECT remaining,slots,until FROM quota WHERE agent=?", (agent,)).fetchone()
        if row is None:
            return {"state": "HOLD_UNKNOWN"}
        q = dict(row)
        try:
            valid = datetime.fromisoformat(q["until"]) > utc()
        except (TypeError, ValueError):
            valid = False
        q["state"] = ("HOLD_STALE" if not valid else "HOLD_RESERVE" if q["remaining"] <= 10
                      else "HOLD_SLOTS" if q["slots"] <= 0 else "OPERATOR_ATTESTED_MANUAL")
        return q

    def catalog(self):
        data = {}
        for name, info in AGENTS.items():
            entry = {"channel": info["channel"], "parallel_cap": info["parallel"],
                     "quota": self.quota(name), "model_calls": "BLOCKED_UNVERIFIED",
                     "mode": "MANUAL_HANDOFF_ONLY", "docs": info.get("docs")}
            if name in ADAPTERS:
                executable, docs, argv = ADAPTERS[name]
                entry["adapter"] = {"executable": executable, "docs": docs,
                                    "operator_probe_argv": [executable, *argv],
                                    "probe_status": "NOT_RUN"}
            data[name] = entry
        return {"budget_rub": 0, "paid_fallback": False, "providers": data}

    def status(self):
        counts = {r["state"]: r["n"] for r in self.db.execute(
            "SELECT state,count(*) AS n FROM tasks GROUP BY state")}
        return {"counts": counts, "budget_rub": 0, "gateway_model_calls": 0,
                "transport": "stdio", "mode": "reservation" if self.reserve else "read_only",
                "context_mode": "BOUNDED_METADATA_FALLBACK", "context_mode_mcp": "NOT_RUN"}

    def packet(self, task):
        need(isinstance(task, str) and ID.fullmatch(task), "Invalid task ID")
        need(self.agent is not None, "Bound agent required")
        need(self.agent != "local-opencode", "HOLD: local pilot quality restriction")
        q = self.quota(self.agent)
        need(q["state"] in ("OPERATOR_ATTESTED_MANUAL", "HOLD_SLOTS"), "HOLD: quota invalid")
        row = self.db.execute("SELECT spec,state FROM tasks WHERE id=? AND agent=? AND state='assigned'",
                              (task, self.agent)).fetchone()
        need(row is not None, "No assigned task for bound agent")
        data = {"task": json.loads(row["spec"]), "agent": self.agent,
                "dispatch": "MANUAL_REQUIRED", "context_mode": "BOUNDED_METADATA_FALLBACK",
                "max_packet_bytes": MAX_PACKET, "source_bytes": 0,
                "instructions": "Read AGENTS.md. Only assigned scope. Return commit and test evidence; no secrets, paid calls, APK/AAB or merges."}
        need(len(compact(data).encode()) <= MAX_PACKET, "Packet byte cap")
        return data

    def tools(self):
        choices = [
            tool("lab_status", "Aggregate queue status; no source or credentials.", schema()),
            tool("provider_catalog", "Provider adapters and operator-attested quota; not live quota.", schema()),
            tool("task_packet", "Bound agent's assigned task metadata only.", schema(
                {"task": {"type": "string", "maxLength": 64}}, ["task"]))]
        if self.reserve:
            choices.append(tool(WRITE_TOOL, "Explicit local reservation only; never starts a model.", schema(
                {"limit": {"type": "integer", "minimum": 1, "maximum": 10}}, ["limit"]), False))
        return choices

    def call(self, name, args):
        need(isinstance(args, dict), "Arguments must be object")
        if name in ("lab_status", "provider_catalog"):
            need(not args, "Unexpected arguments")
            return self.status() if name == "lab_status" else self.catalog()
        if name == "task_packet":
            need(set(args) == {"task"}, "Expected task only")
            return self.packet(args["task"])
        if name == WRITE_TOOL and self.reserve:
            need(set(args) == {"limit"} and type(args["limit"]) is int and 1 <= args["limit"] <= 10,
                 "Expected integer limit 1..10")
            ledger = Ledger(self.path)
            try:
                batch = ledger.claim_many(self.agent, args["limit"])
                return {"reserved": [item["id"] for item in batch], "dispatch": "MANUAL_REQUIRED"}
            finally:
                ledger.db.close()
        raise ValueError("Tool unavailable")

    def handle(self, req):
        def error(code, message):
            return {"jsonrpc": "2.0", "id": rid, "error": {"code": code, "message": message}}
        rid = req.get("id") if isinstance(req, dict) else None
        if (not isinstance(req, dict) or req.get("jsonrpc") != "2.0"
                or not isinstance(req.get("method"), str)
                or ("id" in req and type(rid) not in (int, str, type(None)))):
            rid = None
            return error(-32600, "Invalid Request")
        method = req["method"]
        params = req.get("params", {})
        if "id" not in req:
            if method == "notifications/initialized" and self.phase == "initializing":
                self.phase = "ready"
            return None
        if not isinstance(params, dict):
            return error(-32602, "Invalid params")
        if method == "initialize":
            if self.phase != "new" or not isinstance(params.get("protocolVersion"), str):
                return error(-32602, "Invalid initialization")
            requested = params["protocolVersion"]
            self.phase = "initializing"
            result = {"protocolVersion": requested if requested in VERSIONS else VERSIONS[0],
                      "capabilities": {"tools": {}},
                      "serverInfo": {"name": "dalveter-ai-mcp-gateway", "version": "0.1.0"}}
        elif method == "ping":
            result = {}
        elif self.phase != "ready":
            return error(-32002, "Server not initialized")
        elif method == "tools/list":
            result = {"tools": self.tools()}
        elif method == "tools/call":
            if not isinstance(params.get("name"), str):
                return error(-32602, "Invalid tool name")
            try:
                data = self.call(params["name"], params.get("arguments", {}))
                result = {"content": [{"type": "text", "text": compact(data)}], "isError": False}
            except ValueError as e:
                result = {"content": [{"type": "text", "text": str(e)}], "isError": True}
            except sqlite3.Error:
                result = {"content": [{"type": "text", "text": "Ledger error; contact operator"}], "isError": True}
        else:
            return error(-32601, "Method not found")
        return {"jsonrpc": "2.0", "id": rid, "result": result}


def serve(gateway, source, sink):
    while True:
        line = source.readline(MAX_FRAME + 1)
        if not line:
            return
        if len(line) > MAX_FRAME:
            # Close instead of buffering/draining an attacker-controlled frame.
            return
        try:
            request = json.loads(line, parse_constant=lambda _: (_ for _ in ()).throw(ValueError()))
            response = gateway.handle(request)
        except (ValueError, UnicodeError, RecursionError):
            response = {"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Parse error"}}
        if response is not None:
            sink.write(compact(response).encode("utf-8") + b"\n")
            sink.flush()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db", required=True)
    parser.add_argument("command", choices=("serve", "copilot-config", "client-config"))
    parser.add_argument("--agent", choices=sorted(AGENTS))
    parser.add_argument("--client", choices=("copilot", "gemini", "qwen", "opencode"))
    parser.add_argument("--allow-reserve", action="store_true")
    args = parser.parse_args()
    if args.command == "client-config":
        if not args.client or args.allow_reserve:
            parser.error("client-config requires --client and is read-only")
        print(json.dumps(client_config(args.db, args.client, args.agent), indent=2))
        return
    if args.command == "copilot-config":
        print(json.dumps(config(args.db, args.agent, args.allow_reserve), indent=2))
        return
    gateway = Gateway(args.db, args.agent, args.allow_reserve)
    try:
        serve(gateway, sys.stdin.buffer, sys.stdout.buffer)
    finally:
        gateway.close()


if __name__ == "__main__":
    main()
