#!/usr/bin/env python3
"""Fetch one pinned public source snapshot for offline review, never execute it."""
import argparse, json, pathlib, re, subprocess, tempfile, hashlib
root = pathlib.Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument("repository")
p.add_argument("--out", required=True, type=pathlib.Path, help="External review cache, outside checkout")
args = p.parse_args()
records = json.loads((root / "research/PRIORITY_REVISIONS.json").read_text())
record = next((r for r in records if r["repository"] == args.repository), None)
if not record:
    p.error("Repository must be in the pinned priority registry")
repo, sha = record["repository"], record["revision"]
if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo) or not re.fullmatch(r"[0-9a-f]{40}", sha):
    p.error("Invalid repository or SHA")
out = args.out.resolve()
if out == root or root in out.parents:
    p.error("Cache must be outside project checkout")
out.mkdir(parents=True, exist_ok=True)
target = out / (repo.replace("/", "__") + "-" + sha + ".tar")
if target.exists():
    p.error("Snapshot already exists; do not overwrite")
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["git", "init", "--bare", tmp], check=True, timeout=30)
    subprocess.run(["git", "-C", tmp, "-c", "protocol.file.allow=never", "fetch", "--depth=1", "--no-tags", "https://github.com/" + repo + ".git", sha], check=True, timeout=300)
    actual = subprocess.check_output(["git", "-C", tmp, "rev-parse", "FETCH_HEAD"], text=True).strip()
    if actual != sha:
        raise SystemExit("Revision mismatch")
    subprocess.run(["git", "-C", tmp, "archive", "--format=tar", "--output=" + str(target), sha], check=True, timeout=180)
with target.open("rb") as f:
    digest = hashlib.file_digest(f, "sha256").hexdigest()
target.with_suffix(".sha256").write_text(digest + "  " + target.name + "\n")
print(target, digest)
print("Review LICENSE/NOTICE, nested components and data rights before integration; do not execute downloaded code.")
