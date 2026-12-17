import importlib.util
from pathlib import Path
import sys
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("runner", Path(__file__).with_name("run-source-checks.py"))
module = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = module
spec.loader.exec_module(module)


class RunnerTest(unittest.TestCase):
    def test_dry_run_does_not_confuse_jvm_metadata_or_resources_with_apk(self):
        ordinary = ":app:bundleDebugClassesToRuntimeJar SKIPPED\n:app:packageDebugResources SKIPPED\n:app:packageDebugUnitTestForUnitTest SKIPPED"
        self.assertIsNone(module.PACKAGING.search(ordinary))
        for task in ("assembleDebug", "installDebug", "bundleRelease", "packageDebugAndroidTest", "packageReleaseApk"):
            self.assertIsNotNone(module.PACKAGING.search(f":app:{task} SKIPPED"))

    def test_status_keeps_missing_dependencies_separate_from_assertions(self):
        self.assertEqual("PASS", module.classify(0, ""))
        self.assertEqual("FAIL", module.classify(1, "Test failed"))
        self.assertEqual("BLOCKED", module.classify(1, "No cached version available for offline mode"))
        self.assertEqual("BLOCKED", module.classify(1, "SDK location not found"))

    def test_package_check_does_not_remove_existing_artifact(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.assertFalse(module.packaged(root))
            i = root / "app/build/outputs/stale.AAB"
            i.parent.mkdir(parents=True)
            i.write_bytes(b"synthetic marker, not a bundle")
            self.assertTrue(module.packaged(root))
            self.assertTrue(i.exists())

    def test_reports_both_formats_and_preserves_detail(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            module.finish(out, "abc", [module.Row("device", "NOT_RUN", "not a physical check")])
            self.assertIn('"status": "NOT_RUN"', (out / "report.json").read_text())
            self.assertIn("device | NOT_RUN |", (out / "report.md").read_text())


if __name__ == "__main__":
    unittest.main()
