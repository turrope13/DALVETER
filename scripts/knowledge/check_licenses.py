#!/usr/bin/env python3
"""Check every bundled encyclopedia photo license. Exits 1 on the first problem."""
import argparse
import json
from collections import Counter
from pathlib import Path

from photo_policy import LICENSE_PATHS, license_findings

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets"
APP_MATCHER = Path(__file__).resolve().parents[2] / "app/src/main/java/ru/dikora/app/data/knowledge/KnowledgePhotoMetadata.kt"


def matcher_drift(source):
    """Expand the Kotlin version template and compare each code to its exact deed."""
    actual = {}
    for line in source.splitlines():
        keys, arrow, path = line.strip().partition(" -> ")
        if not arrow or not keys.startswith('"') or not path.startswith('"/'):
            continue
        for quoted in keys.split(","):
            key = quoted.strip().strip('"')
            actual[key] = path.strip('"').replace(
                "${key.substringAfterLast('-')}", key.rsplit("-", 1)[-1]
            )
    return [code for code, path in LICENSE_PATHS.items() if actual.get(code.upper()) != path]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets", type=Path, default=ASSETS)
    args = parser.parse_args()
    root = args.assets
    catalog = json.loads((root / "knowledge/catalog-v1.json").read_text(encoding="utf-8"))
    credits = json.loads((root / "knowledge/photo-credits.json").read_text(encoding="utf-8"))
    findings = license_findings(catalog, credits)
    findings.extend(f"app matcher no longer accepts {pattern}" for pattern in matcher_drift(APP_MATCHER.read_text(encoding="utf-8")))
    counts = Counter()
    for credit in credits.values():
        gallery = credit.get("gallery") if isinstance(credit.get("gallery"), list) else []
        for photo in [credit, *gallery]:
            if isinstance(photo, dict):
                counts[photo.get("license")] += 1
    print(f"photos {sum(counts.values())}  articles {len(credits)}  allowed deeds {len(LICENSE_PATHS)}")
    for code, count in sorted(counts.items(), key=lambda item: (-item[1], str(item[0]))):
        print(f"  {count:4}  {code}")
    if findings:
        print(f"{len(findings)} license problem(s):")
        for finding in findings:
            print(f"  {finding}")
        return 1
    print("licenses ok")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
