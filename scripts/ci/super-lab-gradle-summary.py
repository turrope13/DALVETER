#!/usr/bin/env python3
"""Write a short GitHub Job Summary from a teed Gradle log. Never hides the process exit code."""
from __future__ import annotations

import argparse
import os
import pathlib
import re
import sys

INTERESTING = re.compile(
    r"(e: file://|error: |FAILED|Conflicting declarations|Unresolved reference|e: )",
    re.IGNORECASE,
)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--log", required=True)
    parser.add_argument("--title", required=True)
    parser.add_argument("--exit", type=int, required=True)
    args = parser.parse_args()
    log_path = pathlib.Path(args.log)
    text = log_path.read_text(encoding="utf-8", errors="replace") if log_path.is_file() else ""
    lines = [line.rstrip() for line in text.splitlines() if INTERESTING.search(line)]
    unique: list[str] = []
    seen: set[str] = set()
    for line in lines:
        key = line.strip()
        if key and key not in seen:
            seen.add(key)
            unique.append(line)
        if len(unique) >= 40:
            break
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    body = [
        f"## {args.title}",
        "",
        f"- Gradle exit: `{args.exit}`",
        f"- Log: `{log_path.name}` ({log_path.stat().st_size if log_path.is_file() else 0} bytes)",
        "",
    ]
    if unique:
        body.append("```")
        body.extend(unique)
        body.append("```")
        body.append("")
    else:
        body.append("No compile/test failure lines matched in the Gradle log.")
        body.append("")
    rendered = "\n".join(body)
    if summary:
        pathlib.Path(summary).open("a", encoding="utf-8").write(rendered)
    sys.stdout.write(rendered)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
