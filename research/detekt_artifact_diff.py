#!/usr/bin/env python3
"""Compare two DALVETER Detekt evidence bundles; never changes the gate."""
import argparse
import hashlib
import json
import re
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path
from zipfile import BadZipFile, ZipFile

XML_LIMIT = 20 * 1024 * 1024


def load_artifact(path, expected_sha):
    if not re.fullmatch(r"[0-9a-f]{40}", expected_sha):
        raise ValueError("Expected a full lowercase Git commit SHA")
    limits = {"commit.txt": 128, "SHA256SUMS.txt": 256, "checkstyle.xml": XML_LIMIT}
    with ZipFile(path) as archive:
        if sorted(archive.namelist()) != sorted(limits):
            raise ValueError("Expected exactly the three Detekt evidence files")
        for name, limit in limits.items():
            if archive.getinfo(name).file_size > limit:
                raise ValueError(f"Evidence file too large: {name}")
        if archive.read("commit.txt").decode("ascii").strip() != expected_sha:
            raise ValueError("Evidence commit does not match requested SHA")
        xml = archive.read("checkstyle.xml")
        fields = archive.read("SHA256SUMS.txt").decode("ascii").split()
        if fields != [hashlib.sha256(xml).hexdigest(), "checkstyle.xml"]:
            raise ValueError("Detekt report checksum mismatch")
    if b"<!DOCTYPE" in xml.upper():
        raise ValueError("Unexpected XML document type")
    root = ET.fromstring(xml)
    if root.tag != "checkstyle":
        raise ValueError("Expected Checkstyle report")
    findings = defaultdict(list)
    for entry in root.findall("file"):
        name = entry.attrib["name"]
        for error in entry.findall("error"):
            key = (name, error.attrib["source"], error.attrib["message"])
            findings[key].append(int(error.attrib["line"]))
    return findings


def compare(base, head):
    added, removed = [], []
    for key in sorted(base.keys() | head.keys()):
        before, now = sorted(base.get(key, [])), sorted(head.get(key, []))
        delta = len(now) - len(before)
        if delta:
            path, rule, message = key
            row = {
                "path": path,
                "rule": rule.rsplit(".", 1)[-1],
                "message": message,
                "count": abs(delta),
                "previous_lines": before,
                "current_lines": now,
            }
            (added if delta > 0 else removed).append(row)
    return {
        "added_count": sum(row["count"] for row in added),
        "removed_count": sum(row["count"] for row in removed),
        "added": added,
        "removed": removed,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base_artifact", type=Path)
    parser.add_argument("head_artifact", type=Path)
    parser.add_argument("--base-sha", required=True)
    parser.add_argument("--head-sha", required=True)
    args = parser.parse_args()
    try:
        base = load_artifact(args.base_artifact, args.base_sha)
        head = load_artifact(args.head_artifact, args.head_sha)
    except (OSError, BadZipFile, ET.ParseError, ValueError, KeyError) as error:
        parser.exit(2, f"{error}\n")
    result = {"base_sha": args.base_sha, "head_sha": args.head_sha, **compare(base, head)}
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
