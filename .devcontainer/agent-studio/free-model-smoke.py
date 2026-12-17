#!/usr/bin/env python3
"""Opt-in, bounded OpenCode smoke using only freshly re-verified free model IDs."""
import argparse
import concurrent.futures
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import tempfile
import time

TASKS = (
    ("navigation", "deepseek-v4.1-flash-free",
     "def norm(deg): return ((deg + 180) % 360) - 180\n"
     "Compute norm(181) + norm(-181) + norm(360). Reply exactly one integer.", "0"),
    ("archive", "hy4-flash-free",
     "def mode(raw): return 'FULL' if raw == 'complete' else 'PARTIAL'\n"
     "Evaluate mode('legacy'); reply exactly one word.", "PARTIAL"),
    ("search", "deepseek-v4.1-flash-free",
     "def query(s): return 'SEARCH' if 0 < len(s.strip()) <= 3 else 'STOP'\n"
     "Evaluate query('  deer  '); reply exactly one word.", "STOP"),
)
DENIED = re.compile(r"403|429|billing|region|not available|not found|unauthori[sz]ed|authentication|payment", re.I)


def allowed_models():
    return sorted({task[1] for task in TASKS})


def run_one(task, executable):
    name, model, source, expected = task
    started = time.monotonic()
    status = "BLOCKED"
    detail = "provider rejected or quota unavailable; no fallback used"
    with tempfile.TemporaryDirectory(prefix="dalveter-opencode-free-") as place:
        cfg = {
            "autoupdate": False, "enabled_providers": ["opencode"], "permission": {"*": "deny"},
            "model": "opencode/" + model, "small_model": "opencode/" + model,
        }
        env = {"PATH": "/usr/local/bin:/usr/bin:/bin", "HOME": place,
               "XDG_CACHE_HOME": place+"/cache", "XDG_DATA_HOME": place+"/data",
               "XDG_CONFIG_HOME": place+"/config", "OPENCODE_CONFIG_CONTENT": json.dumps(cfg),
               "OPENCODE_DISABLE_AUTOUPDATE": "true", "CI": "true", "NO_COLOR": "1"}
        try:
            p = subprocess.Popen([executable, "run", "--format", "json", "--title", f"synthetic {name}",
                                  "--model", "opencode/" + model, source],
                                 cwd=place, env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                 start_new_session=True)
            try:
                out, err = p.communicate(timeout=42)
            except subprocess.TimeoutExpired:
                try:
                    os.killpg(p.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                p.communicate()
                detail = "provider response timed out; no retry"
            else:
                if len(out)+len(err) > 200000:
                    detail = "unexpected output volume"
                else:
                    events = []
                    for line in out.splitlines():
                        try:
                            x = json.loads(line)
                            if isinstance(x, dict):
                                events.append(x)
                        except ValueError:
                            pass
                    if any(e.get("type") == "tool_use" for e in events):
                        status, detail = "FAIL", "unexpected tool request"
                    elif p.returncode == 0 and not any(e.get("type") == "error" for e in events):
                        answer = "".join(str(e.get("part", {}).get("text") or "") for e in events
                                         if e.get("type") == "text").strip()
                        if answer:
                            status = "PASS" if answer == expected else "FAIL"
                            detail = "exact fixture answer" if status == "PASS" else "response differs from fixture"
                    elif not DENIED.search((out+err).decode(errors="replace")):
                        detail = "CLI or provider error; no fallback used"
        except OSError:
            detail = "OpenCode unavailable"
    return {"task": name, "model": "opencode/" + model, "status": status,
            "detail": detail, "seconds": round(time.monotonic()-started, 2),
            "fixture_sha256": hashlib.sha256(source.encode()).hexdigest()}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--free-price-verified-today", action="store_true",
                   help="Required: exact slugs both input/output zero in today's official pricing; no account/keys")
    p.add_argument("--output", type=Path, required=True, help="new local JSON report outside repository")
    args = p.parse_args()
    if not args.free_price_verified_today:
        p.error("No network call: verify exact models are still listed as free by OpenCode first")
    cli = shutil.which("opencode")
    if not cli:
        p.error("OpenCode binary not installed")
    with args.output.open("x", encoding="utf-8") as f:
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            rows = list(pool.map(lambda task: run_one(task, cli), TASKS[:2]))
        # Do not send even an independent third probe if either path hits a provider gate.
        rows.append(run_one(TASKS[2], cli) if all(x["status"] == "PASS" for x in rows) else
                    {"task":"search","status":"NOT_RUN","detail":"Stopped at earlier provider or quality gate"})
        json.dump(rows, f, indent=2)
        f.write("\n")
    print(json.dumps(rows))
    return 0 if all(x["status"] == "PASS" for x in rows) else 2


if __name__ == "__main__":
    raise SystemExit(main())
