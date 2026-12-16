#!/usr/bin/env python3
"""Summarize Detekt Checkstyle XML without suppressing or modifying findings."""
import argparse
import json
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

EXCEPTION_RULES = {"ThrowingExceptionFromFinally", "SwallowedException",
                   "TooGenericExceptionCaught", "TooGenericExceptionThrown",
                   "RethrowCaughtException", "InstanceOfCheckForException"}
COMPLEXITY_RULES = {"CyclomaticComplexMethod", "ComplexCondition", "LongMethod",
                    "NestedBlockDepth", "LongParameterList", "LargeClass", "TooManyFunctions"}
STYLE_RULES = {"MaxLineLength", "MagicNumber", "WildcardImport", "FunctionNaming"}

def classify(rule):
    if rule in EXCEPTION_RULES:
        return "P1_exception_review"
    if rule in COMPLEXITY_RULES:
        return "P2_complexity_review"
    if rule in STYLE_RULES:
        return "P3_style_or_constants"
    return "P2_other_review"

def summarize(root, limit=25):
    if root.tag != "checkstyle":
        raise ValueError("Expected Checkstyle report")
    counts, categories, files = Counter(), Counter(), Counter()
    candidates = []
    for entry in root.findall("file"):
        path = entry.get("name", "unknown")
        for error in entry.findall("error"):
            rule = error.get("source", "unknown").rsplit(".", 1)[-1]
            category = classify(rule)
            counts[rule] += 1
            categories[category] += 1
            if category == "P1_exception_review":
                files[path] += 1
                candidates.append({"path": path, "line": error.get("line"), "rule": rule})
    candidates.sort(key=lambda item: (item["rule"] != "ThrowingExceptionFromFinally",
                                      item["rule"] != "SwallowedException",
                                      item["path"], int(item["line"] or 0), item["rule"]))
    return {"total": sum(counts.values()), "by_rule": dict(counts.most_common()),
            "by_priority": dict(sorted(categories.items())),
            "exception_hotspots": dict(files.most_common(10)),
            "exception_locations": candidates[:limit],
            "scope": "Heuristic triage only; findings require review, not confirmed defects."}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    print(json.dumps(summarize(ET.parse(args.report).getroot()), ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
