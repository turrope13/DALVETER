#!/usr/bin/env python3
"""Lightweight agent orchestrator (ЭТАП013 §4) — stdlib + SQLite only.

Usage:
  orchestrator.py add ID "description" [--prio P] [--dep ID]... [--accept TEXT]
  orchestrator.py run [--max N]      # process up to N queued tasks
  orchestrator.py list [--status S]  # stats
  orchestrator.py recover            # stale RUNNING -> QUEUED/FAILED
  orchestrator.py models             # verify model sha256
Safety: loopback endpoint only, isolated work dirs, credential-stripped env,
RAM guard (MIN_AVAIL_MB), timeouts, bounded retries. Git/CI integration is
done by the Arena agent after REVIEW — local agents never push.
"""
import argparse, ast, json, sys, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import task_queue, resource_guard, model_registry, agent_runner, result_validator, recovery

def cmd_add(a):
    con = task_queue.connect()
    task_queue.add(con, a.id, a.description, priority=a.prio, deps=tuple(a.dep or ()),
                   acceptance=a.accept or "", timeout_s=a.timeout)
    print(f"QUEUED {a.id} p{a.prio}")

def cmd_run(a):
    con = task_queue.connect()
    done = 0
    while done < a.max:
        row = task_queue.claim_next(con)
        if not row:
            break
        tid = row["id"]
        t0 = time.time()
        res = agent_runner.run_task(tid, row["description"], row["timeout_s"] or 300)
        checks = {"runner": res}
        # objective validation when acceptance names a python check
        acc = (row["acceptance"] or "").strip()
        status = "REVIEW" if res.get("ok") else "FAILED"
        if res.get("ok") and acc.startswith("pyfile:"):
            # pyfile:path::fn::cases-json
            spec = acc[len("pyfile:"):]
            path_s, fn, cases_s = spec.split("::", 2)
            try:
                cases = json.loads(cases_s)
            except json.JSONDecodeError:
                cases = ast.literal_eval(cases_s)
            v = result_validator.validate_python_function(
                Path(res["workdir"]) / path_s, fn, cases)
            checks["validate"] = v
            status = "VERIFIED" if v.get("ok") else "FAILED"
        elif res.get("ok") and acc.startswith("exists:"):
            p = Path(res["workdir"]) / acc[len("exists:"):]
            checks["exists"] = p.exists()
            status = "REVIEW" if p.exists() else "FAILED"
        err = None if status in ("REVIEW", "VERIFIED") else str(res)[:300]
        task_queue.update(con, tid, status=status, result=json.dumps(res, ensure_ascii=False)[:4000],
                          checks=json.dumps(checks, ensure_ascii=False)[:4000], error=err)
        print(f"{status} {tid} elapsed={res.get('elapsed_s')}s files={res.get('files')}")
        done += 1
    if done == 0:
        print("nothing runnable (empty queue, unmet deps, or resource guard)")
    print("stats:", task_queue.stats(con))

def cmd_list(a):
    con = task_queue.connect()
    for r in task_queue.list_tasks(con, a.status):
        print(f"{r['status']:9} p{r['priority']} {r['id']:20} "
              f"attempts={r['attempts']} {r['description'][:50]}")

def cmd_stats(a):
    con = task_queue.connect()
    print(json.dumps(task_queue.stats(con), indent=1))

def cmd_recover(a):
    print("recovered:", recovery.recover_stale())

def cmd_models(a):
    model_registry.save_registry()
    for mid in model_registry.MODELS:
        print(mid, model_registry.verify(mid))

def main():
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    p = sub.add_parser("add"); p.add_argument("id"); p.add_argument("description")
    p.add_argument("--prio", type=int, default=2); p.add_argument("--dep", action="append")
    p.add_argument("--accept", default=""); p.add_argument("--timeout", type=int, default=300)
    p.set_defaults(fn=cmd_add)
    p = sub.add_parser("run"); p.add_argument("--max", type=int, default=1); p.set_defaults(fn=cmd_run)
    p = sub.add_parser("list"); p.add_argument("--status", default=None); p.set_defaults(fn=cmd_list)
    p = sub.add_parser("stats"); p.set_defaults(fn=cmd_stats)
    p = sub.add_parser("recover"); p.set_defaults(fn=cmd_recover)
    p = sub.add_parser("models"); p.set_defaults(fn=cmd_models)
    a = ap.parse_args(); a.fn(a)

if __name__ == "__main__":
    main()
