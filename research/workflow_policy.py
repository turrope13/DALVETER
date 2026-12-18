#!/usr/bin/env python3
"""Conservative workflow policy check. Not a shell sandbox or full semantic audit."""
import re
from pathlib import Path

ACTION=re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_./-]+)?@[a-f0-9]{40}\Z")
DIRECT_GRADLE=re.compile(r"(?m)^\s*(?:(?:bash|sh)\s+)?(?:\./)?(?:gradlew|gradle)(?:\s|$)")
ALLOWED_RUNNERS={"ubuntu-latest","ubuntu-24.04"}
NATIVE_PARITY_WORKFLOW = "dalveter-ai-studio-native-parity.yml"
NATIVE_PARITY_REFS = frozenset({
    "validation/overnight-data-integrity-20261216",
    "validation/overnight-integrated-candidate-20261217",
    "validation/overnight-field-weather-map-20261217",
    "validation/overnight-preparation-restore-20261217",
    "validation/overnight-privacy-journal-20261217",
    "validation/overnight-knowledge-receipts-notices-20261217",
})
FULL_ANDROID_SOURCE = (
    "bash gradlew --no-daemon --continue --console=plain -PdalveterNativeAi=false "
    "-ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 "
    ":app:testDebugUnitTest :app:lintDebug"
)
FIELD_ANDROID_SOURCE = (
    "bash gradlew --no-daemon -I \"$RUNNER_TEMP/compose-shards.gradle\" "
    "--continue --console=plain -PdalveterNativeAi=false "
    "-ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 "
    ":app:testDebugUnitTest :app:lintDebug"
)
SUPER_LAB_COMPILE_SOURCE = (
    "bash gradlew --no-daemon -I gradle/verify-no-packaging.init.gradle --console=plain "
    "-PdalveterNativeAi=false -ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 "
    ":app:compileDebugUnitTestKotlin"
)
SUPER_LAB_ANDROID_SOURCE = (
    "bash gradlew --no-daemon -I \"$RUNNER_TEMP/super-lab-shards.gradle\" "
    "-I gradle/verify-no-packaging.init.gradle --continue --console=plain -PdalveterNativeAi=false "
    "-ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 "
    ":app:testDebugUnitTest :app:lintDebug"
)
BACKUP_DOCUMENT_SOURCE = (
    "bash gradlew --no-daemon --console=plain -PdalveterNativeAi=false "
    "-ProbolectricRepoUrl=https://maven-central.storage-download.googleapis.com/maven2 "
    ":app:testDebugUnitTest --tests ru.dikora.app.data.backup.BackupArchiveDocumentTest "
    "--tests ru.dikora.app.data.backup.BackupArchiveTest"
)
MANIFEST_SOURCE = (
    "bash gradlew --no-daemon --console=plain -PdalveterNativeAi=false "
    ":app:processDebugMainManifest"
)

def reviewed_source_pair(command, task_graph_path):
    """Return the two exact accepted shell lines; a runtime argument array is never an allowance."""
    return frozenset((command, f"{command} --dry-run | tee {task_graph_path}"))


# Dedicated Android workflows are authorized; source-only jobs remain restricted.
# Match the exact reviewed command lines, not merely a filename or task substring.
ANDROID_GRADLE_LINES = {
    (NATIVE_PARITY_WORKFLOW, "android-native"): {
        "bash gradlew --no-daemon -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a :app:assembleDebug",
    },
    ("dalveter-backup-document.yml", "backup-document"): reviewed_source_pair(
        BACKUP_DOCUMENT_SOURCE, '"$RUNNER_TEMP/backup-document-tasks.txt"'
    ),
    ("dalveter-candidate-manifest.yml", "candidate-manifest"): reviewed_source_pair(
        MANIFEST_SOURCE, "candidate-manifest-evidence/gradle-tasks.txt"
    ),
    ("dalveter-candidate-quality.yml", "android-source-only"): reviewed_source_pair(
        FULL_ANDROID_SOURCE, '"$RUNNER_TEMP/candidate-tasks.txt"'
    ),
    ("dalveter-field-reliability-validation.yml", "android-jvm-partition"): reviewed_source_pair(
        FIELD_ANDROID_SOURCE, '"$RUNNER_TEMP/candidate-tasks.txt"'
    ),
    ("dalveter-super-lab-android.yml", "compile-kotlin"): {SUPER_LAB_COMPILE_SOURCE},
    ("dalveter-super-lab-android.yml", "android-jvm"): {
        SUPER_LAB_ANDROID_SOURCE,
        f'{SUPER_LAB_ANDROID_SOURCE} --dry-run 2>&1 | tee "$RUNNER_TEMP/super-lab-tasks.txt"',
    },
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
    if workflow_name == NATIVE_PARITY_WORKFLOW:
        push = events.get("push") if isinstance(events, dict) else None
        branches = push.get("branches") if isinstance(push, dict) else None
        if not (
            isinstance(events, dict) and set(events) == {"push"}
            and isinstance(push, dict) and set(push) == {"branches"}
            and isinstance(branches, list) and branches
            and all(isinstance(ref, str) and ref in NATIVE_PARITY_REFS for ref in branches)
        ):
            issues.append("Native parity must use only its reviewed validation branch push refs")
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
                if workflow_name == NATIVE_PARITY_WORKFLOW:
                    action = uses.split("@", 1)[0].casefold()
                    if action == "actions/upload-artifact":
                        issues.append(name+": native parity must not upload artifacts")
                    elif action != "actions/checkout":
                        issues.append(name+": native parity only permits the pinned checkout action")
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
