#!/usr/bin/env python3
"""Compare Checkstyle reports per path and rule; no findings are suppressed."""
import argparse
import json
from collections import Counter
from pathlib import Path, PurePosixPath
import xml.etree.ElementTree as ET

def index(root):
    if root.tag != "checkstyle":
        raise ValueError("Expected Checkstyle root")
    counts = Counter()
    for entry in root.findall("file"):
        path = entry.attrib["name"].replace("\\", "/")
        candidate = PurePosixPath(path)
        if candidate.is_absolute() or ".." in candidate.parts or not path.startswith("app/src/"):
            raise ValueError("Expected repository-relative application source path")
        for finding in entry.findall("error"):
            rule = finding.attrib["source"].rsplit(".", 1)[-1]
            if not rule:
                raise ValueError("Empty rule")
            counts[(path, rule)] += 1
    return counts

def compare(previous, current):
    before, after = index(previous), index(current)
    changes = []
    for path, rule in sorted(before.keys() | after.keys()):
        old, new = before[(path, rule)], after[(path, rule)]
        if old != new:
            changes.append(dict(path=path, rule=rule, before=old, after=new, delta=new-old))
    increases = sorted((x for x in changes if x["delta"] > 0),
                       key=lambda x: (-x["delta"], x["path"], x["rule"]))
    decreases = sorted((x for x in changes if x["delta"] < 0),
                       key=lambda x: (x["delta"], x["path"], x["rule"]))
    return dict(previous=sum(before.values()), current=sum(after.values()),
                increases=increases, decreases=decreases,
                scope="Per-file/rule counts; identical-count replacements require manual review.")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("previous", type=Path)
    parser.add_argument("current", type=Path)
    args = parser.parse_args()
    print(json.dumps(compare(ET.parse(args.previous).getroot(),
                             ET.parse(args.current).getroot()), indent=2))

if __name__ == "__main__":
    main()
