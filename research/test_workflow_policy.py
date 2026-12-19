import unittest
import importlib.util
from pathlib import Path
from workflow_policy import inspect, parse_workflow
def fixture():
    return {"permissions":{"contents":"read"},"on":{"push":{}},
            "jobs":{"test":{"runs-on":"ubuntu-24.04","steps":[{"uses":"actions/checkout@"+"a"*40,"with":{"persist-credentials":"false"}},{"run":"python3 scripts/lab/run.py"}]}}}
class PolicyTests(unittest.TestCase):
    def test_good(self):
        self.assertEqual(inspect(fixture()),[])
    def test_write(self):
        d=fixture();d["permissions"]["contents"]="write";self.assertTrue(inspect(d))
    def test_unpinned(self):
        d=fixture();d["jobs"]["test"]["steps"][0]["uses"]="actions/checkout@v4";self.assertTrue(inspect(d))
    def test_credentials(self):
        d=fixture();d["jobs"]["test"]["steps"][0]["with"]={};self.assertTrue(inspect(d))
    def test_packaging(self):
        d=fixture();d["jobs"]["test"]["steps"][1]["run"]="echo test\n./gradlew assembleDebug";self.assertTrue(inspect(d))
    def test_dedicated_android_exact_commands(self):
        d = fixture()
        d["jobs"]["debug"] = d["jobs"].pop("test")
        d["jobs"]["debug"]["steps"][1]["run"] = "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug"
        self.assertEqual(inspect(d, "dalveter-android-validation.yml"), [])
        self.assertTrue(inspect(d, "other.yml"))
        self.assertTrue(inspect(d, "dalveter-native-android-validation.yml"))
        self.assertTrue(inspect(d))
    def test_dedicated_android_does_not_allow_arbitrary_gradle(self):
        d = fixture()
        d["jobs"]["debug"] = d["jobs"].pop("test")
        for command in (
            "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleRelease",
            "bash gradlew --version; bash gradlew publish",
            "if ! bash gradlew :app:bundleRelease; then",
            "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug && echo unsafe",
        ):
            d["jobs"]["debug"]["steps"][1]["run"] = command
            self.assertTrue(inspect(d, "dalveter-android-validation.yml"), command)
    def test_dedicated_native_retains_security_checks(self):
        d = fixture()
        d["jobs"]["arm64"] = d["jobs"].pop("test")
        d["jobs"]["arm64"]["steps"][1]["run"] = "bash gradlew --no-daemon -PdalveterNativeAi=true -PdalveterNativeAbi=arm64-v8a :app:assembleDebug"
        self.assertEqual(inspect(d, "dalveter-native-android-validation.yml"), [])
        d["permissions"]["contents"] = "write"
        self.assertTrue(inspect(d, "dalveter-native-android-validation.yml"))
    def test_emulator_only_debug_command(self):
        d = fixture()
        d["jobs"]["emulator"] = d["jobs"].pop("test")
        step = d["jobs"]["emulator"]["steps"][1]
        step["run"] = "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug"
        self.assertEqual(inspect(d, "dalveter-emulator-smoke.yml"), [])
        step["run"] = "bash gradlew :app:assembleRelease"
        self.assertTrue(inspect(d, "dalveter-emulator-smoke.yml"))
    def test_target_event(self):
        d=fixture();d["on"]["pull_request_target"]={};self.assertTrue(inspect(d))
    def test_runner(self):
        d=fixture();d["jobs"]["test"]["runs-on"]="self-hosted";self.assertTrue(inspect(d))
@unittest.skipUnless(importlib.util.find_spec("yaml"), "PyYAML is installed in workflow-review")
class WorkflowParserTests(unittest.TestCase):
    def test_on_and_false_remain_strings(self):
        doc = parse_workflow("on: push\npermissions:\n  contents: read\njobs: {}\n")
        self.assertEqual(doc["on"], "push")
        self.assertEqual(parse_workflow("x: false")["x"], "false")
    def test_duplicate_keys_rejected(self):
        for text in ("on: push\non: pull_request_target", "jobs: {a: {runs-on: ubuntu-latest, runs-on: self-hosted}}"):
            with self.assertRaises(ValueError):
                parse_workflow(text)
    def test_custom_tags_and_aliases_rejected(self):
        for text in ("x: !unknown value", "x: &a [*a]", "x: &a value\ny: *a", "x: {<<: {a: b}}"):
            with self.assertRaises(ValueError):
                parse_workflow(text)

@unittest.skipUnless(importlib.util.find_spec("yaml"), "PyYAML is installed in workflow-review")
class ConfiguredAndroidWorkflowPolicyTests(unittest.TestCase):
    native = "dalveter-ai-studio-native-parity.yml"
    files = (
        native,
        "dalveter-backup-document.yml",
        "dalveter-candidate-manifest.yml",
        "dalveter-candidate-quality.yml",
        "dalveter-field-reliability-validation.yml",
        "dalveter-super-lab-android.yml",
    )

    def load_checked_in(self, name):
        path = Path(__file__).resolve().parents[1] / ".github" / "workflows" / name
        return parse_workflow(path.read_text(encoding="utf-8"))

    def test_existing_reviewed_gradle_workflows_pass_policy(self):
        for name in self.files:
            with self.subTest(workflow=name):
                self.assertEqual(inspect(self.load_checked_in(name), name), [])

    def test_full_source_only_command_disallows_packaging_or_arbitrary_args(self):
        for replacement in (
            'bash gradlew "${args[@]}"',
            "bash gradlew --no-daemon -PdalveterNativeAi=false :app:assembleDebug",
            "bash gradlew --no-daemon :app:bundleRelease",
        ):
            with self.subTest(replacement=replacement):
                name = "dalveter-candidate-quality.yml"
                doc = self.load_checked_in(name)
                steps = doc["jobs"]["android-source-only"]["steps"]
                step = next(step for step in steps if step.get("name", "").startswith("Full Android JVM"))
                step["run"] += "\n" + replacement
                self.assertIn(
                    "android-source-only: unreviewed Gradle command in Android workflow",
                    inspect(doc, name),
                )

    def test_native_cannot_extend_to_other_refs_events_or_upload(self):
        for change in ("main", "tag", "pr", "dispatch", "upload", "release", "x86"):
            with self.subTest(change=change):
                doc = self.load_checked_in(self.native)
                steps = doc["jobs"]["android-native"]["steps"]
                if change == "main":
                    doc["on"]["push"]["branches"].append("main")
                elif change == "tag":
                    doc["on"]["push"]["tags"] = ["release-*"]
                elif change in ("pr", "dispatch"):
                    doc["on"]["pull_request" if change == "pr" else "workflow_dispatch"] = {}
                elif change == "upload":
                    steps.append({"uses": "actions/upload-artifact@" + "a" * 40})
                else:
                    step = next(step for step in steps if step.get("name", "").startswith("Compile ARM64"))
                    old, new = (":app:assembleDebug", ":app:assembleRelease") if change == "release" else ("-PdalveterNativeAbi=arm64-v8a", "-PdalveterNativeAbi=x86_64")
                    step["run"] = step["run"].replace(old, new)
                expected = (
                    "Native parity must use only its reviewed validation branch push refs"
                    if change in ("main", "tag", "pr", "dispatch") else
                    "android-native: native parity must not upload artifacts" if change == "upload" else
                    "android-native: unreviewed Gradle command in Android workflow"
                )
                self.assertIn(expected, inspect(doc, self.native))

    def test_gradle_allowance_does_not_follow_job_rename(self):
        doc = self.load_checked_in(self.native)
        doc["jobs"]["other"] = doc["jobs"].pop("android-native")
        self.assertIn("other: direct Gradle invocation not allowed in source lab", inspect(doc, self.native))

    def test_super_lab_exact_source_commands_pass(self):
        name = "dalveter-super-lab-android.yml"
        self.assertEqual([], inspect(self.load_checked_in(name), name))

    def test_super_lab_compile_rejects_packaging_and_removal_of_gate(self):
        name = "dalveter-super-lab-android.yml"
        for replacement in (
            lambda run: run.replace(":app:compileDebugUnitTestKotlin", ":app:assembleDebug"),
            lambda run: run.replace("-I gradle/verify-no-packaging.init.gradle ", ""),
        ):
            doc = self.load_checked_in(name)
            step = next(s for s in doc["jobs"]["compile-kotlin"]["steps"] if s.get("id") == "compile")
            step["run"] = replacement(step["run"])
            self.assertTrue(any(issue.startswith("compile-kotlin:") for issue in inspect(doc, name)))

    def test_super_lab_is_scoped_and_cannot_add_packaging(self):
        name = "dalveter-super-lab-android.yml"
        doc = self.load_checked_in(name)
        self.assertNotIn("main", doc["on"]["push"]["branches"])
        self.assertIn("pull_request", doc["on"])
        steps = doc["jobs"]["android-jvm"]["steps"]
        step = next(step for step in steps if step.get("id") == "test")
        step["run"] += "\nbash gradlew --no-daemon :app:assembleDebug"
        self.assertIn("android-jvm: unreviewed Gradle command in Android workflow", inspect(doc, name))

if __name__=="__main__":
    unittest.main()
