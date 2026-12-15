#!/usr/bin/env python3
"""Verify reference-only source provenance and exact Git blob content; no network."""
import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def checked_file(relative, prefix):
    p = Path(relative)
    if p.is_absolute() or ".." in p.parts or p.parts[:len(prefix)] != prefix:
        raise ValueError(f"Unsafe path: {relative}")
    full = ROOT / p
    if full.resolve() != full or not full.is_file():
        raise ValueError(f"Missing or symlinked file: {relative}")
    return full

def git_blob_hash(data):
    return hashlib.sha1(b"blob " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()

def main():
    manifest = json.loads((ROOT / "research/UPSTREAM_FILES.json").read_text(encoding="utf-8"))
    revisions = json.loads((ROOT / "research/PRIORITY_REVISIONS.json").read_text(encoding="utf-8"))
    pins = {r["repository"]: r for r in revisions}
    seen = set()
    failures = []
    for entry in manifest:
        try:
            relative = entry["path"]
            if relative in seen:
                raise ValueError("Duplicate manifest path")
            seen.add(relative)
            if entry["status"] != "reference_only":
                raise ValueError("Expected reference-only status")
            pin = pins[entry["repository"]]
            if entry["revision"] != pin["revision"] or not re.fullmatch(r"[0-9a-f]{40}", entry["revision"]):
                raise ValueError("Revision mismatch")
            if pin.get("license_evidence") != entry["license_evidence"]:
                raise ValueError("License evidence mismatch")
            checked_file(entry["license_evidence"], ("research", "license-evidence"))
            source = checked_file(relative, ("research", "upstream"))
            if git_blob_hash(source.read_bytes()) != entry["git_blob_sha1"]:
                raise ValueError("Git blob digest mismatch")
        except (KeyError, ValueError, OSError, TypeError) as exc:
            failures.append(f"{entry.get('path', '?')}: {exc}")
    actual = {p.relative_to(ROOT).as_posix() for p in (ROOT / "research/upstream").rglob("*")
              if p.suffix.lower() in {".kt", ".java"}}
    if actual != seen:
        failures.append(f"Untracked or missing files: {sorted(actual ^ seen)}")
    for failure in failures:
        print(f"FAIL: {failure}")
    print(f"Reference files: {len(seen)}; issues: {len(failures)}")
    return int(bool(failures))

if __name__ == "__main__":
    raise SystemExit(main())
