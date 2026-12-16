import unittest

from merged_manifest_gate import MAX_XML, validate

XML = """<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ru.dikora.app">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
  <application android:allowBackup="false" android:usesCleartextTraffic="false"
      android:allowTaskReparenting="false" android:taskAffinity=""
      android:fullBackupContent="@xml/backup_rules" android:dataExtractionRules="@xml/data_extraction_rules">
    <activity android:name="ru.dikora.app.MainActivity" android:exported="true" android:taskAffinity="">
      <intent-filter><action android:name="android.intent.action.MAIN"/>
      <category android:name="android.intent.category.LAUNCHER"/></intent-filter>
    </activity>
  </application>
</manifest>"""


class TestMergedManifest(unittest.TestCase):
    def test_verified_manifest(self):
        self.assertEqual(validate(XML.encode()), [])

    def test_backup_references_must_remain_exact(self):
        for name in ("backup_rules", "data_extraction_rules"):
            with self.subTest(name=name):
                self.assertTrue(validate(XML.replace(f"@xml/{name}", "@xml/other").encode()))

    def test_network_config_is_not_silently_accepted(self):
        edited = XML.replace("<application ", '<application android:networkSecurityConfig="@xml/new" ')
        self.assertTrue(validate(edited.encode()))

    def test_exported_addition_rejected(self):
        extra = '<receiver android:name="other.Notice" android:exported="true"/>'
        self.assertTrue(validate(XML.replace("</application>", extra + "</application>").encode()))

    def test_invalid_encoding_declarations_and_size_rejected(self):
        inputs = (XML.encode("utf-16"), b"<!DOCTYPE manifest>" + XML.encode(),
                  b"x" * (MAX_XML + 1), b"<manifest>", b"\xff")
        for index, value in enumerate(inputs):
            with self.subTest(index=index):
                self.assertTrue(validate(value))
