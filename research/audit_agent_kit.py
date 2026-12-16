#!/usr/bin/env python3
"""Offline agent-kit integrity and optional bounded upstream blob verification."""
import argparse
import hashlib
import json
import re
import sys
import urllib.request
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[1]
HEX = re.compile(r"[0-9a-f]{40}\Z")
REPO = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+\Z")
SEG = re.compile(r"[A-Za-z0-9_.-]+\Z")
MAX_BYTES = 256 * 1024

def safe_path(value):
    p = PurePosixPath(value)
    return bool(p.parts) and not p.is_absolute() and all(
        part not in {".", ".."} and SEG.fullmatch(part) for part in p.parts
    ) and p.as_posix() == value

def git_blob(data):
    return hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()

def validate(lock, pins, root):
    errors = []
    verified = {(p["repository"], p["revision"]) for p in pins
                if p.get("status") == "revision_and_root_license_verified"}
    sources = {}
    for s in lock["sources"]:
        sid = s["id"]
        if sid in sources or not SEG.fullmatch(sid):
            errors.append("invalid or duplicate source id: " + sid)
        sources[sid] = s
        if not REPO.fullmatch(s["repository"]) or not HEX.fullmatch(s["revision"]) or not HEX.fullmatch(s["blob_sha"]):
            errors.append("invalid source identity: " + sid)
        if (s["repository"], s["revision"]) not in verified:
            errors.append("source revision not in verified registry: " + sid)
        if not safe_path(s["path"]) or not s["path"].endswith("/SKILL.md"):
            errors.append("invalid upstream skill path: " + sid)
    names = set()
    for skill in lock["skills"]:
        name = skill["name"]
        if name in names or not re.fullmatch(r"dalveter-[a-z-]+", name):
            errors.append("invalid or duplicate skill: " + name)
        names.add(name)
        expected = ".agents/skills/" + name + "/SKILL.md"
        if skill["path"] != expected or not safe_path(skill["path"]):
            errors.append("invalid local path: " + name)
            continue
        path = root / expected
        if not path.is_file() or path.resolve() != path or path.stat().st_size > MAX_BYTES:
            errors.append("missing, linked or oversized local skill: " + name)
            continue
        body = path.read_text(encoding="utf-8")
        if not body.startswith("---\nname: " + name + "\n") or "AGENTS.md" not in body:
            errors.append("invalid skill header or project policy: " + name)
        if not skill["sources"] or len(set(skill["sources"])) != len(skill["sources"]):
            errors.append("missing or duplicate references: " + name)
        for sid in skill["sources"]:
            s = sources.get(sid)
            if s is None:
                errors.append("unknown source reference: " + sid)
                continue
            url = f'https://github.com/{s["repository"]}/blob/{s["revision"]}/{s["path"]}'
            if url not in body:
                errors.append("missing pinned reference: " + name + "/" + sid)
    return errors

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError("unexpected upstream redirect")

def verify_upstream(s):
    url = f'https://raw.githubusercontent.com/{s["repository"]}/{s["revision"]}/{s["path"]}'
    opener = urllib.request.build_opener(NoRedirect())
    with opener.open(url, timeout=15) as response:
        data = response.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES or git_blob(data) != s["blob_sha"]:
        raise ValueError("upstream blob size/hash mismatch: " + s["id"])

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify-upstream", action="store_true")
    args = parser.parse_args()
    lock = json.loads((ROOT / "research/AGENT_KIT_LOCK.json").read_text())
    pins = json.loads((ROOT / "research/PRIORITY_REVISIONS.json").read_text())
    errors = validate(lock, pins, ROOT)
    verified = 0
    if args.verify_upstream and not errors:
        for s in lock["sources"]:
            try:
                verify_upstream(s)
                verified += 1
            except (OSError, ValueError) as exc:
                errors.append(str(exc))
    print(json.dumps({"local_skills": len(lock["skills"]), "pinned_sources": len(lock["sources"]),
                      "upstream_blobs_verified": verified, "errors": errors}, indent=2))
    return int(bool(errors))

if __name__ == "__main__":
    sys.exit(main())
