#!/usr/bin/env python3
"""Compare current Detekt rule counts to a reviewed budget, without suppressing results."""
import argparse
import json
import xml.etree.ElementTree as ET
from pathlib import Path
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

def main():
    p=argparse.ArgumentParser()
    p.add_argument("report",type=Path)
    p.add_argument("baseline",type=Path)
    a=p.parse_args()
    baseline=json.loads(a.baseline.read_text())
    if baseline.get("tool")!="detekt-1.23.8":
        raise ValueError("Incompatible baseline")
    result=assess(summarize(ET.parse(a.report).getroot()),baseline)
    print(json.dumps(result,indent=2))
    return int(bool(result["increases"]))
if __name__=="__main__":
    raise SystemExit(main())
