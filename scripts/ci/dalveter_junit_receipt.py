#!/usr/bin/env python3
"""Emit a bounded, public-safe receipt for fresh DALVETER map test XML.

Run after the isolated Gradle task. Capture the start time before Gradle and
keep the old reports outside junit-dir. This is not a full-suite or device gate.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import stat
import xml.etree.ElementTree as ET

BASELINE = ("ru.dikora.app.ui.StarterBasemapOverviewUiTest", (
    "firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn",
    "firstOpenInNativeGraphicsAtSameViewport",
))
PROBE = ("ru.dikora.app.ui.StarterMapRootPointerProbeTest", (
    "defaultRootProbe", "nativeRootProbe",
))
CLASSES = {"baseline": (BASELINE,), "probe": (PROBE,), "both": (BASELINE, PROBE)}
OUTCOMES = {"failure": "FAIL", "error": "ERROR", "skipped": "SKIP"}
MAX_XML = 4_000_000


def inspect(root, start, suite_name, methods):
    evidence = {"suite": suite_name, "state": "UNREADABLE", "cases": {}}
    p = root / f"TEST-{suite_name}.xml"
    try:
        # Nonblocking open prevents named pipes from stalling the collector.
        fd = os.open(p, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
        with os.fdopen(fd, "rb") as stream:
            before = os.fstat(stream.fileno())
            if not stat.S_ISREG(before.st_mode):
                return evidence
            if before.st_mtime_ns < start:
                evidence["state"] = "STALE"
                return evidence
            if not 0 < before.st_size <= MAX_XML:
                evidence["state"] = "INVALID_SIZE"
                return evidence
            data = stream.read(MAX_XML + 1)
            after = os.fstat(stream.fileno())
            if (len(data) != before.st_size
                    or before.st_mtime_ns != after.st_mtime_ns
                    or before.st_ctime_ns != after.st_ctime_ns):
                evidence["state"] = "CHANGED_DURING_READ"
                return evidence
    except FileNotFoundError:
        evidence["state"] = "MISSING"
        return evidence
    except OSError:
        return evidence

    try:
        decoded = data.decode("utf-8-sig")
        if "\x00" in decoded or "<!DOCTYPE" in decoded or "<!ENTITY" in decoded:
            raise ValueError
        suite = ET.fromstring(decoded)
    except (UnicodeError, ValueError, ET.ParseError):
        evidence["state"] = "INVALID_XML"
        return evidence

    evidence["sha256"] = hashlib.sha256(data).hexdigest()
    evidence["state"] = "CASE_SET_MISMATCH"
    if suite.tag != "testsuite" or suite.get("name") != suite_name:
        return evidence
    aliases = {name + suffix: name for name in methods for suffix in ("", "()", "[34]", "()[34]")}
    cases = {}
    for case in suite.findall(".//testcase"):
        name = aliases.get(case.get("name"))
        if case.get("classname") != suite_name or name is None or name in cases:
            return evidence
        tags = [OUTCOMES[x.tag] for x in case if x.tag in OUTCOMES]
        if len(tags) > 1:
            return evidence
        cases[name] = tags[0] if tags else "PASS"
    if set(cases) != set(methods):
        return evidence
    evidence["state"] = "EXACT"
    evidence["cases"] = cases
    return evidence


def receipt(root, start, target, exit_code):
    if start <= 0 or exit_code < 0:
        raise ValueError("invalid invocation metadata")
    items = [inspect(Path(root), start, name, methods) for name, methods in CLASSES[target]]
    totals = {"PASS": 0, "FAIL": 0, "ERROR": 0, "SKIP": 0}
    for report in items:
        for state in report["cases"].values():
            totals[state] += 1
    if totals["FAIL"] or totals["ERROR"]:
        status = "FAIL"
    elif exit_code or any(x["state"] != "EXACT" for x in items):
        status = "BLOCKED"
    elif totals["SKIP"]:
        status = "INCOMPLETE"
    else:
        status = "PASS"
    return {"scope": target, "status": status, "gradle_exit": exit_code, "reports": items,
            "executed": totals["PASS"] + totals["FAIL"] + totals["ERROR"], "totals": totals}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--junit-dir", type=Path, required=True)
    parser.add_argument("--started-ns", type=int, required=True)
    parser.add_argument("--scope", choices=tuple(CLASSES), required=True)
    parser.add_argument("--gradle-exit", type=int, required=True)
    args = parser.parse_args()
    if args.started_ns <= 0 or args.gradle_exit < 0:
        parser.error("invalid invocation metadata")
    result = receipt(args.junit_dir, args.started_ns, args.scope, args.gradle_exit)
    print(json.dumps(result, sort_keys=True))
    return {"PASS": 0, "FAIL": 1, "BLOCKED": 2, "INCOMPLETE": 3}[result["status"]]


if __name__ == "__main__":
    raise SystemExit(main())
