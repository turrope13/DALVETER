#!/usr/bin/env python3
"""Emit read-only recovery guidance for held DALVETER lab work."""
import argparse
from contextlib import closing
import json
from pathlib import Path
import sqlite3
import sys

from orchestrator import AGENTS, ID

MAX_HELD = 48
NEXT_STEP = {
    "assigned": "CONFIRM_OLD_WORKER_STOPPED",
    "submitted": "REVIEW_EXACT_SUBMITTED_HEAD",
    "reviewed": "VERIFY_EXACT_ACCEPTANCE_EVIDENCE",
    "blocked": "INSPECT_BLOCKER_IN_PRIVATE_LEDGER",
}


def report(path):
    uri = Path(path).resolve().as_uri() + "?mode=ro"
    with closing(sqlite3.connect(uri, uri=True, timeout=3)) as db:
        rows = db.execute(
            "SELECT id,state,agent FROM tasks WHERE state IN (?,?,?,?) ORDER BY id LIMIT ?",
            (*NEXT_STEP, MAX_HELD + 1),
        ).fetchall()

    tasks = []
    for identifier, state, agent in rows[:MAX_HELD]:
        safe_id = identifier if isinstance(identifier, str) and ID.fullmatch(identifier) else None
        tasks.append({
            "id": safe_id,
            "state": state,
            "assignee": agent if agent in AGENTS else None,
            "disposition": "HOLD",
            "next_step": NEXT_STEP[state],
            "branch_hint": f"agent/{safe_id}" if safe_id is not None else None,
            "branch_hint_status": "UNVERIFIED",
            "termination": "NOT_PROVEN",
        })
    return {"version": 1, "read_only": True, "requeue_authorized": False,
            "truncated": len(rows) > MAX_HELD, "tasks": tasks}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db", required=True, type=Path)
    args = parser.parse_args()
    try:
        result = report(args.db)
    except (sqlite3.Error, OSError, ValueError):
        print("RECOVERY REPORT BLOCKED: existing readable lab ledger required", file=sys.stderr)
        return 1
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
