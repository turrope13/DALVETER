import unittest
import xml.etree.ElementTree as ET
from packaged_manifest_policy import inspect, reconcile_affinities, A, PACKAGE

def fixture():
    return ET.fromstring('''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ru.dikora.app">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
    <application android:allowBackup="false" android:usesCleartextTraffic="false" android:allowTaskReparenting="false" android:taskAffinity="" android:fullBackupContent="@xml/backup_rules" android:dataExtractionRules="@xml/data_extraction_rules">
    <activity android:name="ru.dikora.app.MainActivity" android:exported="true" android:taskAffinity=""><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity>
    <provider android:name="androidx.startup.InitializationProvider" android:exported="false"/>
    </application></manifest>''')

class PackagedManifestTests(unittest.TestCase):
    def test_valid(self):
        self.assertEqual(inspect(fixture())["findings"], [])
    def test_relative_launcher(self):
        root = fixture()
        root.find("application/activity").set(A+"name", ".MainActivity")
        self.assertEqual(inspect(root)["findings"], [])
    def test_duplicate_normalized_name(self):
        root = fixture()
        ET.SubElement(root.find("application"), "activity", {A+"name":".MainActivity", A+"exported":"false"})
        self.assertTrue(inspect(root)["findings"])
    def test_unknown_export_even_with_permission(self):
        root = fixture()
        ET.SubElement(root.find("application"), "receiver", {A+"name":".Other", A+"exported":"true", A+"permission":"android.permission.DUMP"})
        self.assertTrue(inspect(root)["findings"])
    def test_profileinstaller_scope(self):
        root = fixture()
        receiver = ET.SubElement(root.find("application"), "receiver", {
            A+"name":"androidx.profileinstaller.ProfileInstallReceiver",
            A+"exported":"true", A+"permission":"android.permission.DUMP"})
        self.assertFalse(inspect(root)["findings"])
        receiver.attrib.pop(A+"permission")
        self.assertTrue(inspect(root)["findings"])
    def test_implicit_export(self):
        root = fixture()
        root.find("application/provider").attrib.pop(A+"exported")
        self.assertTrue(inspect(root)["findings"])
    def test_sdk_change(self):
        root = fixture()
        root.find("uses-sdk").set(A+"minSdkVersion", "30")
        self.assertTrue(inspect(root)["findings"])
    def test_provider_uri_grants(self):
        root = fixture()
        root.find("application/provider").set(A+"grantUriPermissions", "true")
        self.assertTrue(inspect(root)["findings"])
    def test_task_reparenting(self):
        root = fixture()
        root.find("application/activity").set(A+"allowTaskReparenting", "true")
        self.assertTrue(inspect(root)["findings"])


def raw_fixture(app_affinity='""', activity_affinity='""'):
    return f'''  E: manifest (line=1)
    E: application (line=2)
      A: http://schemas.android.com/apk/res/android:taskAffinity(0x01010012)={app_affinity}
      E: activity (line=3)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="ru.dikora.app.MainActivity" (Raw: "ru.dikora.app.MainActivity")
        A: http://schemas.android.com/apk/res/android:taskAffinity(0x01010012)={activity_affinity}
        E: intent-filter (line=4)
          E: action (line=5)
            A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.MAIN"
'''


class RawAffinityTests(unittest.TestCase):
    def placeholder(self):
        root = fixture()
        root.find("application").set(A+"taskAffinity", "@string/0x1e")
        root.find("application/activity").set(A+"taskAffinity", "@string/0x1e")
        return root

    def test_exact_empty_reconciles(self):
        original = self.placeholder()
        self.assertEqual(inspect(reconcile_affinities(original, raw_fixture()))["findings"], [])
        self.assertEqual(original.find("application").get(A+"taskAffinity"), "@string/0x1e")

    def test_literal_empty_reconciles(self):
        self.assertEqual(inspect(reconcile_affinities(fixture(), raw_fixture()))["findings"], [])

    def test_nonempty_raw_rejected(self):
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw_fixture(activity_affinity='"other.task"'))

    def test_missing_raw_launcher_rejected(self):
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw_fixture().replace("ru.dikora.app.MainActivity", "ru.dikora.app.Other"))

    def test_missing_raw_affinity_rejected(self):
        raw = raw_fixture().replace('        A: http://schemas.android.com/apk/res/android:taskAffinity(0x01010012)=""\n', '')
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw)

    def test_resource_reference_without_literal_proof_rejected(self):
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw_fixture(app_affinity='@0x7f010001'))

    def test_unrelated_resource_string_not_normalized(self):
        root = self.placeholder()
        root.find("application").set(A+"taskAffinity", "@string/custom")
        with self.assertRaises(ValueError):
            reconcile_affinities(root, raw_fixture())

    def test_conflicting_raw_attribute_rejected(self):
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw_fixture(app_affinity='"" (Raw: "other")'))

    def test_duplicate_raw_attribute_rejected(self):
        raw = raw_fixture().replace('      E: activity', '      A: http://schemas.android.com/apk/res/android:taskAffinity(0x01010012)=""\n      E: activity')
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw)

    def test_extra_raw_activity_rejected(self):
        raw = raw_fixture() + '      E: activity (line=6)\n        A: http://schemas.android.com/apk/res/android:name(0x01010003)="ru.dikora.app.Other"\n'
        with self.assertRaises(ValueError):
            reconcile_affinities(self.placeholder(), raw)
