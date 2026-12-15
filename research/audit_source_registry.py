#!/usr/bin/env python3
"""Check source catalogue metadata and licence evidence without fetching or running upstream code."""
import json
import re
from pathlib import Path
from collections import Counter

ROOT = Path(__file__).resolve().parents[1]
VERIFIED = "revision_and_root_license_verified"
PENDING = "revision_verified_license_pending"
CANDIDATE = "candidate_unverified"
SHA = re.compile(r"[a-f0-9]{40}\Z")
REPO = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+\Z")

def audit(registry, revisions, root):
    failures = []
    rows = {}
    pins = {}
    for pin in revisions:
        name = pin["repository"]
        if name.lower() in pins:
            failures.append("Duplicate revision: "+name)
        pins[name.lower()] = pin
    for row in registry:
        name = row["repository"]
        key = name.lower()
        if not REPO.fullmatch(name) or row.get("url") != "https://github.com/"+name:
            failures.append("Invalid repository URL: "+name)
        if key in rows:
            failures.append("Duplicate catalogue entry: "+name)
        rows[key] = row
        status = row.get("status")
        if status not in {VERIFIED, PENDING, CANDIDATE}:
            failures.append("Unknown status: "+name)
        if status in {VERIFIED, PENDING} and not SHA.fullmatch(row.get("revision") or ""):
            failures.append("Invalid revision: "+name)
        if status == CANDIDATE and (row.get("revision") or row.get("license")):
            failures.append("Unverified candidate contains verified-looking metadata: "+name)
        if status == VERIFIED:
            pin = pins.get(key, {})
            for k in ("revision","license","status","license_evidence"):
                if not row.get(k) or row.get(k) != pin.get(k):
                    failures.append(f"Pin mismatch {k}: {name}")
            evidence = Path(row.get("license_evidence") or "")
            path = root / evidence
            if (evidence.is_absolute() or ".." in evidence.parts or
                evidence.parts[:2] != ("research","license-evidence") or
                path.resolve() != path or not path.is_file() or path.stat().st_size == 0):
                failures.append("Missing or invalid license evidence: "+name)
        if row.get("integration") not in {"component_audit_required","review_only_until_approved","reference_only"}:
            failures.append("Unexpected integration status: "+name)
    for key in pins:
        if key not in rows or rows[key].get("status") != VERIFIED:
            failures.append("Orphan verified revision: "+key)
    return {"projects":len(registry),"status_counts":dict(Counter(r.get("status") for r in registry)),
            "verified_pins":len(pins),"failures":failures}
def main():
    data = audit(json.loads((ROOT/"research/SOURCE_REGISTRY.json").read_text()),
                 json.loads((ROOT/"research/PRIORITY_REVISIONS.json").read_text()), ROOT)
    print(json.dumps(data, ensure_ascii=False, indent=2))
    return int(bool(data["failures"]))
if __name__ == "__main__":
    raise SystemExit(main())
