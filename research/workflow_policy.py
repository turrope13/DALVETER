#!/usr/bin/env python3
"""Conservative workflow policy check. Not a shell sandbox or full semantic audit."""
import re
from pathlib import Path

ACTION=re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_./-]+)?@[a-f0-9]{40}\Z")
DIRECT_GRADLE=re.compile(r"(?m)^\s*(?:(?:bash|sh)\s+)?(?:\./)?(?:gradlew|gradle)(?:\s|$)")
ALLOWED_RUNNERS={"ubuntu-latest","ubuntu-24.04"}
# Dedicated Android workflows are authorized; source-only jobs remain restricted.
# Match the exact reviewed command lines, not merely a filename or task substring.
ANDROID_GRADLE_LINES = {
    ("dalveter-emulator-smoke.yml", "emulator"): {
        "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug",
    },
    ("dalveter-android-validation.yml", "debug"): {
        "bash gradlew --version",
        "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug",
        "bash gradlew --no-daemon -PdalveterNativeAi=false -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 :app:testDebugUnitTest",
        'if ! bash gradlew --no-daemon -PdalveterNativeAi=false -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 :app:testDebugUnitTest --tests "$class"; then',
    },
    ("dalveter-native-android-validation.yml", "arm64"): {
        "bash gradlew --version",
        "bash gradlew --no-daemon -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a :app:assembleDebug",
    },
}
GRADLE_TOKEN = re.compile(r"(?<![\w.-])(?:\./)?(?:gradlew|gradle)(?=\s|$)")
def inspect(doc, workflow_name=None):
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
            run = step.get("run", "")
            permitted = ANDROID_GRADLE_LINES.get((workflow_name, name))
            if permitted is None:
                if DIRECT_GRADLE.search(run):
                    issues.append(name + ": direct Gradle invocation not allowed in source lab")
            else:
                for line in run.splitlines():
                    # Conservative check, not a shell parser; inspect embedded invocations too.
                    if GRADLE_TOKEN.search(line) and line.strip() not in permitted:
                        issues.append(name + ": unreviewed Gradle command in Android workflow")
    return issues

def parse_workflow(text):
    """Parse nodes without invoking constructors; preserve YAML scalar spelling.
    Reject custom tags, duplicate keys, aliases and unbounded structures.
    """
    import yaml
    from yaml.nodes import ScalarNode, SequenceNode, MappingNode
    if len(text) > 1024 * 1024:
        raise ValueError("workflow text limit")
    root = yaml.compose(text, Loader=yaml.BaseLoader)
    seen = set()
    prefix = "tag:yaml.org,2002:"
    def convert(node, depth=0):
        if depth > 64 or len(seen) >= 50000 or id(node) in seen:
            raise ValueError("workflow nesting, node count or alias limit")
        seen.add(id(node))
        if isinstance(node, ScalarNode) and node.tag == prefix + "str":
            return node.value
        if isinstance(node, SequenceNode) and node.tag == prefix + "seq":
            return [convert(child, depth + 1) for child in node.value]
        if isinstance(node, MappingNode) and node.tag == prefix + "map":
            result = {}
            for key, value in node.value:
                name = convert(key, depth + 1)
                if not isinstance(name, str) or name in result or name == "<<":
                    raise ValueError("invalid or duplicate workflow key")
                result[name] = convert(value, depth + 1)
            return result
        raise ValueError("unsupported workflow YAML node or tag")
    document = convert(root)
    if not isinstance(document, dict):
        raise ValueError("workflow must be a mapping")
    return document

def main():
    import yaml
    files=sorted(Path(".github/workflows").glob("*.y*ml"))
    if not files:
        raise SystemExit("No workflows found")
    count=0
    for path in files:
        try:
            issues=inspect(parse_workflow(path.read_text()), path.name)
        except (ValueError, TypeError, AttributeError, yaml.YAMLError, RecursionError):
            issues=["Invalid or unsupported workflow YAML"]
        for issue in issues:
            print(f"FAIL {path}: {issue}")
        count+=len(issues)
    print(f"Workflow policy: {len(files)} files, {count} findings")
    return int(bool(count))
if __name__=="__main__":
    raise SystemExit(main())
