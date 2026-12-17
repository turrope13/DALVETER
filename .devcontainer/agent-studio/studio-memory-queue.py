#!/usr/bin/env python3
"""Read-only, one-at-a-time advisory admission for Studio work on Linux."""
import argparse
import json
import re
from pathlib import Path

MIB = 1024 * 1024
FLOORS = {"interactive": 1536 * MIB, "gradle": 2560 * MIB}
RESERVE = 512 * MIB


def counter(value):
    if not re.fullmatch(r"[0-9]{1,20}", value):
        raise ValueError("invalid memory counter")
    return int(value)


def headroom(proc, mount):
    lines = (proc / "meminfo").read_text().splitlines()
    values = [re.fullmatch(r"MemAvailable:\s+([0-9]+) kB", line)
              for line in lines if line.startswith("MemAvailable:")]
    if len(values) != 1 or values[0] is None:
        raise ValueError("MemAvailable unavailable")
    host = counter(values[0][1]) * 1024
    membership = (proc / "self/cgroup").read_text().splitlines()
    rows = [line[3:] for line in membership if line.startswith("0::")]
    # Reject v1/hybrid membership and unverified mount layouts.
    if len(membership) != 1 or len(rows) != 1 or not rows[0].startswith("/"):
        raise ValueError("unverified cgroup v2 membership")
    parts = rows[0].split("/")[1:] if rows[0] != "/" else []
    if any(not part or part in {".", ".."} for part in parts):
        raise ValueError("invalid cgroup path")
    entries = [line.split() for line in (proc / "self/mountinfo").read_text().splitlines()]
    matches = [entry for entry in entries if len(entry) > 9 and entry[4] == str(mount)
               and entry[3] == "/" and entry[entry.index("-") + 1] == "cgroup2"]
    if len(matches) != 1:
        raise ValueError("unverified cgroup mount root")
    limits = [host]
    current = mount.joinpath(*parts)
    if not current.is_dir():
        raise ValueError("cgroup membership directory missing")
    while True:
        limit_file = current / "memory.max"
        maximum = limit_file.read_text().strip()
        used = counter((current / "memory.current").read_text().strip())
        if maximum != "max":
            limits.append(max(0, counter(maximum) - used))
        if current == mount:
            break
        current = current.parent
    if len(limits) == 1:
        raise ValueError("no visible finite cgroup memory limit")
    return min(limits)


def advise(queue, reader):
    try:
        available = reader()
        reason = None
    except (OSError, ValueError, IndexError) as error:
        available, reason = None, str(error)
    admitted = False
    decisions = []
    for job in queue:
        if job == "heavy":
            state = "forbidden"
        elif available is None:
            state = "unknown"
        elif admitted or available < FLOORS[job] + RESERVE:
            state = "defer"
        else:
            state, admitted = "admit", True
        decisions.append({"job": job, "decision": state})
    return {"available_mib": None if available is None else available // MIB,
            "reason": reason, "queue": decisions}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("queue", nargs="+", choices=[*FLOORS, "heavy"])
    args = parser.parse_args()
    result = advise(args.queue, lambda: headroom(Path("/proc"), Path("/sys/fs/cgroup")))
    print(json.dumps(result, ensure_ascii=False))
    return 0 if any(row["decision"] == "admit" for row in result["queue"]) else 2


if __name__ == "__main__":
    raise SystemExit(main())
