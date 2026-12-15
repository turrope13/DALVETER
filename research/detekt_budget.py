#!/usr/bin/env python3
"""Compare current Detekt rule counts to a reviewed budget, without suppressing results."""
import argparse
import json
import xml.etree.ElementTree as ET
from pathlib import Path
from collections import Counter
from detekt_triage import summarize

def assess(current, baseline):
    previous = baseline["by_rule"]
    current = current["by_rule"]
    increases = {k: {"previous": previous.get(k, 0), "current": v}
                 for k, v in sorted(current.items()) if v > previous.get(k, 0)}
    decreases = {k: {"previous": v, "current": current.get(k, 0)}
                 for k, v in sorted(previous.items()) if current.get(k, 0) < v}
    return {"total":sum(current.values()),"baseline_total":sum(previous.values()),
            "increases":increases,"decreases":decreases,
            "scope":"Rule-count regression gate; same-count replacements require review."}

def locations_for_increases(root, increases, per_rule=8):
    """Bounded diagnostic samples; gate still evaluates every finding."""
    if root.tag != "checkstyle" or not 1 <= per_rule <= 25:
        raise ValueError("Invalid report or diagnostic limit")
    grouped = {rule: [] for rule in increases}
    for entry in root.findall("file"):
        path = entry.get("name", "unknown")
        for error in entry.findall("error"):
            rule = error.get("source", "unknown").rsplit(".", 1)[-1]
            if rule in grouped:
                line = error.get("line", "0")
                grouped[rule].append((path, int(line) if line.isdecimal() else 0))
    result = {}
    for rule, locations in sorted(grouped.items()):
        counts = Counter(path for path, _ in locations)
        # One example per most-affected file first; stable order on ties.
        ranked = sorted(counts, key=lambda path: (-counts[path], path))
        first_line = {}
        for path, line in locations:
            first_line[path] = min(first_line.get(path, line), line)
        result[rule] = {
            "files": len(counts),
            "samples": [
                {"path": path, "line": first_line[path], "findings": counts[path]}
                for path in ranked[:per_rule]
            ],
        }
    return result


def main():
    p=argparse.ArgumentParser()
    p.add_argument("report",type=Path)
    p.add_argument("baseline",type=Path)
    a=p.parse_args()
    baseline=json.loads(a.baseline.read_text())
    if baseline.get("tool")!="detekt-1.23.8":
        raise ValueError("Incompatible baseline")
    root = ET.parse(a.report).getroot()
    result = assess(summarize(root), baseline)
    result["increase_locations"] = locations_for_increases(root, result["increases"])
    print(json.dumps(result, indent=2))
    return int(bool(result["increases"]))
if __name__=="__main__":
    raise SystemExit(main())
