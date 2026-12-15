#!/usr/bin/env python3
"""Conservative workflow policy check. Not a shell sandbox or full semantic audit."""
import re
from pathlib import Path

ACTION=re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_./-]+)?@[a-f0-9]{40}\Z")
DIRECT_GRADLE=re.compile(r"(?m)^\s*(?:(?:bash|sh)\s+)?(?:\./)?(?:gradlew|gradle)(?:\s|$)")
ALLOWED_RUNNERS={"ubuntu-latest","ubuntu-24.04"}
def inspect(doc):
    issues=[]
    if doc.get("permissions")!={"contents":"read"}:
        issues.append("Workflow must use contents: read")
    events=doc.get("on",{})
    if isinstance(events,str): events=[events]
    if "pull_request_target" in events:
        issues.append("Forbidden pull_request_target")
    for name, job in doc.get("jobs",{}).items():
        if job.get("runs-on") not in ALLOWED_RUNNERS:
            issues.append(name+": unexpected runner")
        if "permissions" in job and job["permissions"] not in ({},{"contents":"read"}):
            issues.append(name+": unexpected job permissions")
        if "uses" in job:
            issues.append(name+": reusable workflow requires manual review")
        for step in job.get("steps",[]):
            uses=step.get("uses")
            if uses:
                if not ACTION.fullmatch(uses):
                    issues.append(name+": action not pinned by full SHA")
                if uses.startswith("actions/checkout@") and step.get("with",{}).get("persist-credentials")!="false":
                    issues.append(name+": checkout persists credentials")
            if DIRECT_GRADLE.search(step.get("run","")):
                issues.append(name+": direct Gradle invocation not allowed in source lab")
    return issues

def main():
    import yaml
    files=sorted(Path(".github/workflows").glob("*.y*ml"))
    if not files:
        raise SystemExit("No workflows found")
    count=0
    for path in files:
        issues=inspect(yaml.load(path.read_text(),Loader=yaml.BaseLoader))
        for issue in issues:
            print(f"FAIL {path}: {issue}")
        count+=len(issues)
    print(f"Workflow policy: {len(files)} files, {count} findings")
    return int(bool(count))
if __name__=="__main__":
    raise SystemExit(main())
