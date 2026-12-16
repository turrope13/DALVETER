import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from tempfile import TemporaryDirectory
from manifest_policy import check, check_backup, check_source_overlays, A, DOMAINS


def fixture():
    return ET.fromstring('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:allowBackup="false" android:usesCleartextTraffic="false" android:allowTaskReparenting="false" android:taskAffinity="" android:fullBackupContent="@xml/backup_rules" android:dataExtractionRules="@xml/data_extraction_rules"><activity android:name=".MainActivity" android:exported="true" android:taskAffinity=""><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><service android:name=".Local" android:exported="false"/></application></manifest>')


def backup_fixture():
    legacy = ET.Element("full-backup-content")
    modern = ET.Element("data-extraction-rules")
    for node in (legacy, ET.SubElement(modern, "cloud-backup"), ET.SubElement(modern, "device-transfer")):
        for domain in sorted(DOMAINS):
            ET.SubElement(node, "exclude", domain=domain, path=".")
    return legacy, modern


class ManifestTests(unittest.TestCase):
    def test_expected(self):
        self.assertEqual(check(fixture()), [])

    def test_task_affinity_missing(self):
        for path in ("application", "application/activity"):
            with self.subTest(path=path):
                r = fixture()
                r.find(path).attrib.pop(A + "taskAffinity")
                self.assertTrue(check(r))

    def test_task_affinity_nonempty(self):
        for path in ("application", "application/activity"):
            with self.subTest(path=path):
                r = fixture()
                r.find(path).set(A + "taskAffinity", "other.task")
                self.assertTrue(check(r))

    def test_other_activity_affinity(self):
        r = fixture()
        ET.SubElement(r.find("application"), "activity", {
            A + "name": ".Other", A + "exported": "false", A + "taskAffinity": "other.task"
        })
        self.assertTrue(check(r))

    def test_launcher_launch_mode_requires_review(self):
        r = fixture()
        r.find("application/activity").set(A + "launchMode", "singleInstance")
        self.assertTrue(check(r))

    def test_export(self):
        r = fixture(); r.find("application/service").set(A + "exported", "true"); self.assertTrue(check(r))

    def test_backup(self):
        r = fixture(); r.find("application").set(A + "allowBackup", "true"); self.assertTrue(check(r))

    def test_cleartext(self):
        r = fixture(); r.find("application").set(A + "usesCleartextTraffic", "true"); self.assertTrue(check(r))

    def test_reparent(self):
        r = fixture(); r.find("application/activity").set(A + "allowTaskReparenting", "true"); self.assertTrue(check(r))

    def test_implicit_export(self):
        r = fixture(); r.find("application/service").attrib.pop(A + "exported"); self.assertTrue(check(r))

    def test_missing_launcher(self):
        r = fixture(); app = r.find("application"); app.remove(app.find("activity")); self.assertTrue(check(r))

    def test_split_launcher_filter(self):
        r = fixture(); activity = r.find("application/activity"); f = activity.find("intent-filter")
        category = f.find("category"); f.remove(category); ET.SubElement(activity, "intent-filter").append(category)
        self.assertTrue(check(r))

    def test_duplicate_launcher(self):
        r = fixture(); app = r.find("application"); app.append(ET.fromstring(ET.tostring(app.find("activity"))))
        self.assertTrue(check(r))

    def test_backup_reference(self):
        r = fixture(); r.find("application").set(A + "dataExtractionRules", "@xml/other"); self.assertTrue(check(r))

    def test_implicit_reparent(self):
        r = fixture(); r.find("application").attrib.pop(A + "allowTaskReparenting"); self.assertTrue(check(r))

    def test_backup_policy_valid(self):
        self.assertEqual(check_backup(*backup_fixture()), [])

    def test_legacy_missing_domain(self):
        legacy, modern = backup_fixture(); legacy.remove(legacy[0]); self.assertTrue(check_backup(legacy, modern))

    def test_transfer_missing_domain(self):
        legacy, modern = backup_fixture(); transfer = modern.find("device-transfer"); transfer.remove(transfer[0])
        self.assertTrue(check_backup(legacy, modern))

    def test_missing_transfer(self):
        legacy, modern = backup_fixture(); modern.remove(modern.find("device-transfer")); self.assertTrue(check_backup(legacy, modern))

    def test_include(self):
        legacy, modern = backup_fixture(); ET.SubElement(legacy, "include", domain="file", path=".")
        self.assertTrue(check_backup(legacy, modern))

    def test_partial_path(self):
        legacy, modern = backup_fixture()
        modern.find("cloud-backup/exclude").set("path", "partial")
        self.assertTrue(check_backup(legacy, modern))

    def test_alternative_manifest_and_qualified_resources_require_review(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ("main/AndroidManifest.xml", "main/res/xml/backup_rules.xml",
                         "main/res/xml/data_extraction_rules.xml"):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.touch()
            self.assertEqual(check_source_overlays(root), [])
            for name in ("debug/AndroidManifest.xml", "main/res/xml-v31/data_extraction_rules.xml",
                         "release/res/xml/backup_rules.xml"):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.touch()
            self.assertEqual(len(check_source_overlays(root)), 3)

    def test_reviewed_debug_overlay_is_exact(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            path = root / "debug/AndroidManifest.xml"
            path.parent.mkdir()
            safe = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n    xmlns:tools=\"http://schemas.android.com/tools\">\n    <application>\n        <activity android:name=\"androidx.compose.ui.tooling.PreviewActivity\"\n            android:exported=\"false\" tools:replace=\"android:exported\" />\n        <activity android:name=\"androidx.activity.ComponentActivity\"\n            android:exported=\"false\" tools:replace=\"android:exported\" />\n    </application>\n</manifest>\n"
            path.write_text(safe)
            self.assertEqual(check_source_overlays(root), [])
            for altered in (
                safe.replace('android:exported="false"', 'android:exported="true"', 1),
                safe.replace('tools:replace="android:exported"', 'tools:replace="android:exported,android:permission"', 1),
                safe.replace("<application>", '<application android:allowBackup="true">'),
                safe.replace("androidx.activity.ComponentActivity", "other.Activity"),
            ):
                path.write_text(altered)
                self.assertEqual(len(check_source_overlays(root)), 1)

    def test_duplicate_domain(self):
        legacy, modern = backup_fixture(); legacy[0].set("domain", legacy[1].get("domain")); self.assertTrue(check_backup(legacy, modern))

    def test_unknown_transfer_section(self):
        legacy, modern = backup_fixture(); ET.SubElement(modern, "cross-platform-transfer"); self.assertTrue(check_backup(legacy, modern))


if __name__ == "__main__":
    unittest.main()
