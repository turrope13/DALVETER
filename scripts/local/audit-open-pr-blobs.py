#!/usr/bin/env python3
"""Compare fetched origin/pr/* product blobs with HEAD. Does not merge."""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

PRODUCT_PREFIXES = (
    "app/src/main/",
    "app/src/test/",
    "scripts/local/",
    "integration/",
)


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], text=True, stderr=subprocess.DEVNULL).strip()


def pr_refs() -> list[tuple[str, str]]:
    out = git("for-each-ref", "--format=%(refname:short) %(objectname)", "refs/remotes/origin/pr")
    rows = []
    for line in out.splitlines():
        if not line:
            continue
        ref, sha = line.split()
        rows.append((ref, sha))
    return rows


def changed_product_files(ref: str) -> list[str]:
    diff = git("diff", "--name-only", "HEAD", ref)
    files = []
    for path in diff.splitlines():
        if path.startswith(PRODUCT_PREFIXES):
            files.append(path)
    return files


def main() -> int:
    head = git("rev-parse", "HEAD")
    print(f"HEAD {head}")
    for ref, sha in pr_refs():
        files = changed_product_files(ref)
        if not files:
            print(f"{ref} {sha[:12]} PRODUCT_IDENTICAL_TO_HEAD")
            continue
        print(f"{ref} {sha[:12]} product_paths={len(files)}")
        for path in files[:12]:
            try:
                ours = git("rev-parse", f"HEAD:{path}")
            except subprocess.CalledProcessError:
                ours = "MISSING"
            try:
                theirs = git("rev-parse", f"{ref}:{path}")
            except subprocess.CalledProcessError:
                theirs = "MISSING"
            state = "MATCH" if ours == theirs else "DIFF"
            print(f"  {state} {path}")
        if len(files) > 12:
            print(f"  … {len(files) - 12} more")
    return 0


if __name__ == "__main__":
    sys.exit(main())
