#!/usr/bin/env python3
"""Build a CycloneDX 1.5 SBOM JSON from a Gradle `dependencies` report.

Usage:
    ./gradlew -q :app:dependencies --configuration debugRuntimeClasspath > deps.txt
    python3 dep_sbom.py deps.txt --out sbom.cdx.json

Honest limitations: coordinates come from Gradle's resolved dependency
report; the report itself was produced in CI by the real Gradle resolution,
but no checksums/lockfile verification is performed here.
"""

from __future__ import annotations

import argparse
import datetime
import json
import re
import sys
from pathlib import Path

ENTRY = re.compile(r"^([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+)")
LEADING = re.compile(r"^[\s|+\\-]+")


def parse(path: Path) -> list[dict]:
    seen: dict[tuple[str, str, str], dict] = {}
    for raw in path.read_text(errors="ignore").splitlines():
        line = LEADING.sub("", raw.strip())
        line = re.sub(r"\s*\((?:\*|c|c\+)\)\s*$", "", line).strip()
        if line.startswith("project ") or ":" not in line:
            continue
        m = ENTRY.match(line)
        if not m:
            continue
        group, artifact, version = m.groups()
        if version in {"unspecified", ""} or group == "project":
            continue
        key = (group, artifact, version)
        if key not in seen:
            seen[key] = {
                "type": "library",
                "bom-ref": f"pkg:maven/{group}/{artifact}@{version}",
                "name": artifact,
                "version": version,
                "group": group,
                "purl": f"pkg:maven/{group}/{artifact}@{version}",
            }
    return sorted(seen.values(), key=lambda c: (c["group"], c["name"], c["version"]))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("deps", type=Path)
    parser.add_argument("--out", type=Path, default=None)
    parser.add_argument("--component-name", default="ru.dikora.app")
    args = parser.parse_args()
    if not args.deps.exists():
        print(f"dependency report not found: {args.deps}", file=sys.stderr)
        return 2
    components = parse(args.deps)
    bom = {
        "bomFormat": "CycloneDX",
        "specVersion": "1.5",
        "version": 1,
        "metadata": {
            "timestamp": datetime.datetime.utcnow().strftime("%Y-%m-%dT%H:%M:%SZ"),
            "tools": [{"vendor": "ARENA Android Ultra Super Lab", "name": "dep_sbom.py", "version": "1.0"}],
            "component": {
                "type": "application",
                "bom-ref": f"pkg:maven/local/{args.component_name}",
                "name": args.component_name,
                "version": "debug",
            },
        },
        "components": components,
    }
    text = json.dumps(bom, indent=2, ensure_ascii=False) + "\n"
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(text)
    else:
        sys.stdout.write(text)
    print(f"components: {len(components)}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
