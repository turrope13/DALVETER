#!/usr/bin/env python3
"""Check acceptance inventory, not release readiness. No network or packaging."""
import json
import re
import subprocess
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SHA = re.compile(r"[0-9a-f]{40}\Z")
RUN = re.compile(r"https://github\.com/turrope13/DALVETER/actions/runs/[0-9]+\Z")
STATUSES = {"PASS", "FAIL", "BLOCKED", "NOT_RUN"}

def validate(matrix, historical, root):
    errors = []
    baseline = matrix.get("baseline_source", "")
    if not SHA.fullmatch(baseline) or not SHA.fullmatch(matrix.get("baseline_app_tree", "")):
        errors.append("invalid baseline SHA or app tree")
    rows = matrix.get("features", [])
    ids = [row.get("id") for row in rows]
    if len(set(ids)) != len(ids) or any(not isinstance(i, str) or not i for i in ids):
        errors.append("invalid or duplicate feature IDs")
    expected = {row["id"] for row in historical["features"]}
    carried = {row["id"] for row in rows if row.get("origin") == "historical"}
    if carried != expected:
        errors.append("historical feature IDs changed or missing")
    gates = matrix.get("gates", [])
    if len(gates) != 14 or {g.get("id") for g in gates} != {f"R{i:02}" for i in range(1, 15)}:
        errors.append("missing or duplicate release gates")
    for gate in gates:
        if gate.get("state") not in {"IN_PROGRESS", "NOT_RUN", "BLOCKED", "FAIL"}:
            errors.append("gate closure requires independent acceptance review: " + str(gate.get("id")))
    for row in rows:
        ident = str(row.get("id"))
        if row.get("scope") != "REVIEW_REQUIRED":
            errors.append(ident + ": scope changes require review")
        if row.get("origin") not in {"historical", "current"}:
            errors.append(ident + ": invalid origin")
        for field in ("host_status", "android_status"):
            if row.get(field) not in STATUSES:
                errors.append(ident + ": invalid " + field)
        if row.get("android_status") == "PASS":
            errors.append(ident + ": Android PASS forbidden in source-only inventory")
        if row.get("host_status") == "PASS":
            evidence = row.get("host_evidence", {})
            if evidence.get("sha") != baseline or not RUN.fullmatch(evidence.get("run", "")) or not evidence.get("groups") or evidence.get("scope") != "targeted host check only":
                errors.append(ident + ": missing or stale host evidence")
        if row.get("origin") == "current" and not row.get("files"):
            errors.append(ident + ": missing source references")
        for name in row.get("files", []):
            path = root / name
            if not path.resolve().is_relative_to(root.resolve()) or not path.is_file():
                errors.append(ident + ": missing or unsafe source reference " + name)
    return errors

def main():
    matrix = json.loads((ROOT / "research/RELEASE_MATRIX.json").read_text())
    historical = json.loads((ROOT / "FEATURE_MATRIX.json").read_text())
    errors = validate(matrix, historical, ROOT)
    for error in errors:
        print("FAIL", error)
    print("Release inventory:", len(matrix["features"]), "rows;", len(matrix["gates"]), "gates")
    print("Host status:", dict(Counter(r["host_status"] for r in matrix["features"])))
    print("Android status:", dict(Counter(r["android_status"] for r in matrix["features"])))
    try:
        current = subprocess.run(["git", "rev-parse", "HEAD:app"], cwd=ROOT, check=True,
                                 capture_output=True, text=True, timeout=10).stdout.strip()
    except (OSError, subprocess.SubprocessError):
        current = None
    if current != matrix["baseline_app_tree"]:
        print("Current app tree differs or is unavailable; historical host evidence must not certify current source.")
    else:
        print("App tree matches host evidence baseline (not Android certification).")
    # Lexical candidates only, not a call graph or a proof of absence.
    for path in sorted((ROOT / "app/src/main/java").rglob("*.kt")):
        for i, line in enumerate(path.read_text().splitlines(), 1):
            if re.search(r"\baddTrip\s*\(", line):
                print("Legacy addTrip candidate:", path.relative_to(ROOT), i)
    print("Inventory findings:", len(errors))
    return int(bool(errors))

if __name__ == "__main__":
    raise SystemExit(main())
