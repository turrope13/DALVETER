#!/usr/bin/env python3
"""Super Lab workflow must not duplicate push+PR on the Arena product branch."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WF = ROOT / ".github/workflows/dalveter-super-lab-android.yml"
BRANCH = "arena/f693796a-dalveter"


def main() -> None:
    text = WF.read_text(encoding="utf-8")
    push, rest = text.split("pull_request:", 1)
    if BRANCH in push:
        raise SystemExit(f"FAIL Super Lab push still targets {BRANCH}")
    if BRANCH in rest:
        raise SystemExit(f"FAIL Super Lab pull_request unexpectedly names {BRANCH}")
    if "arena/dalveter-super-lab-20261218" not in push:
        raise SystemExit("FAIL Super Lab push lost dedicated lab branch")
    if "cancel-in-progress: true" not in text:
        raise SystemExit("FAIL Super Lab concurrency cancel-in-progress missing")
    print("PASS super-lab CI dedupe (no push on Arena product branch)")


if __name__ == "__main__":
    main()
