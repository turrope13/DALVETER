"""Fail closed on renamed, missing, repeated, failed or skipped D003 methods."""
import json
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RESULTS = ROOT / "app/build/test-results/testDebugUnitTest"


def verify(expected, folder=RESULTS):
    seen = set()
    reports = []
    for path in sorted(folder.glob("TEST-*.xml")):
        root = ET.parse(path).getroot()
        name = root.attrib["name"]
        if name in seen or name not in expected:
            raise ValueError(f"Unexpected suite {name}")
        seen.add(name)
        cases = root.findall("testcase")
        names = [c.attrib["name"] for c in cases]
        counts = {field: int(root.attrib[field]) for field in ("tests", "errors", "failures", "skipped")}
        if counts != dict(tests=len(cases), errors=0, failures=0, skipped=0):
            raise ValueError(f"{name}: {counts}")
        if sorted(names) != sorted(expected[name]) or not names or len(set(names)) != len(names):
            raise ValueError(f"Method mismatch {name}: {set(names) ^ set(expected[name])}")
        if any(c.attrib["classname"] != name or any(c.find(t) is not None
               for t in ("failure", "error", "skipped")) for c in cases):
            raise ValueError(f"Method result mismatch {name}")
        reports.append(dict(name=name, cases=names, **counts))
    if not seen or seen != set(expected):
        raise ValueError(f"Missing suites {set(expected) - seen}")
    return reports


if __name__ == "__main__":
    suites = json.loads((ROOT / "TEST_RESULTS.json").read_bytes())["android"]["suites"]
    checked = verify({r["name"]: r["cases"] for r in suites})
    print({r["name"]: r["tests"] for r in checked})
