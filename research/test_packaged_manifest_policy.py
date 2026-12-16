import unittest
import xml.etree.ElementTree as ET
from packaged_manifest_policy import inspect, A, PACKAGE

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
