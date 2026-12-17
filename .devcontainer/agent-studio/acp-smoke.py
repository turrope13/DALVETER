#!/usr/bin/env python3
"""Synthetic ACP protocol tests; OpenCode optional initialize-only, never send it a prompt."""
import argparse
import concurrent.futures
import json
import os
from pathlib import Path
import queue
import shutil
import subprocess
import sys
import tempfile
import threading
import time


def probe(command, expected_mode=None):
    with tempfile.TemporaryDirectory(prefix="dalveter-acp-", ignore_cleanup_errors=True) as d:
        env = {"HOME": d, "XDG_CONFIG_HOME": d + "/config", "XDG_DATA_HOME": d + "/data",
               "XDG_CACHE_HOME": d + "/cache", "PATH": "/usr/local/bin:/usr/bin:/bin",
               "CI": "true", "OPENCODE_DISABLE_AUTOUPDATE": "true", "OPENCODE_DISABLE_MODELS_FETCH": "true",
               "OPENCODE_CONFIG_CONTENT": json.dumps({"autoupdate": False, "enabled_providers": [],
                                                      "permission": {"*": "deny"}})}
        p = subprocess.Popen(command, cwd=d, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                             stderr=subprocess.DEVNULL, encoding="utf-8")
        messages = queue.Queue(maxsize=64)

        def collect():
            for raw in p.stdout:
                messages.put(raw, timeout=10)

        t = threading.Thread(target=collect, daemon=True)
        t.start()
        events = []

        def request(message_id, method, params):
            p.stdin.write(json.dumps({"jsonrpc": "2.0", "id": message_id, "method": method, "params": params}) + "\n")
            p.stdin.flush()
            until = time.monotonic() + 15
            while (seconds := until - time.monotonic()) > 0:
                text = messages.get(timeout=seconds)
                if len(text) > 65536:
                    raise RuntimeError("Unexpected message size")
                msg = json.loads(text)
                if msg.get("id") == message_id and "method" not in msg:
                    if "result" not in msg:
                        raise RuntimeError(f"{method} rejected")
                    return msg["result"]
                if "id" in msg:
                    raise RuntimeError("Unexpected server request; refusing client tool execution")
                events.append(msg)
            raise TimeoutError(method)

        try:
            answer = request(1, "initialize", {"protocolVersion": 1, "clientCapabilities": {},
                                               "clientInfo": {"name": "dalveter-acp-smoke", "version": "1.0.0"}})
            if answer.get("protocolVersion") != 1:
                raise RuntimeError("Unsupported ACP version")
            if expected_mode:
                s = request(2, "session/new", {"cwd": d, "mcpServers": []})["sessionId"]
                result = request(3, "session/prompt", {"sessionId": s,
                                 "prompt": [{"type": "text", "text": "synthetic private-metadata-free probe"}]})
                updates = [x.get("params", {}).get("update", {}) for x in events if x.get("method") == "session/update"]
                expected = f"DALVETER ACP FIXTURE {expected_mode} PASS (no model or repository access)"
                if result.get("stopReason") != "end_turn" or not any(
                    u.get("content", {}).get("text") == expected for u in updates
                ):
                    raise RuntimeError("No exact fixture message")
            return answer.get("agentInfo", {}).get("name", "unknown")
        finally:
            p.terminate()
            try:
                p.wait(timeout=3)
            except subprocess.TimeoutExpired:
                p.kill()
                p.wait()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--opencode-init", action="store_true",
                   help="Optional real OpenCode handshake only; no prompt, auth or project context")
    args = p.parse_args()
    fixture = str(Path(__file__).with_name("acp-fixture.py").resolve())
    modes = ("NAVIGATION", "BACKUP")
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        jobs = [pool.submit(probe, [sys.executable, fixture, mode], mode) for mode in modes]
        for mode, job in zip(modes, jobs):
            print(mode, "PASS", job.result(), flush=True)
    if args.opencode_init:
        cli = shutil.which("opencode")
        if not cli:
            print("OpenCode BLOCKED (binary not available)")
            return 2
        try:
            print("OpenCode initialize PASS", probe([cli, "acp"]), flush=True)
        except (RuntimeError, subprocess.SubprocessError, queue.Empty, OSError):
            print("OpenCode initialize BLOCKED (no compatible handshake; no prompt sent)")
            return 2
    else:
        print("OpenCode initialize NOT_RUN")
    return 0


if __name__ == "__main__":
    sys.exit(main())
