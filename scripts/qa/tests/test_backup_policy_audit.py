import tempfile
import unittest
from pathlib import Path
from backup_policy_audit import DOMAINS, verify

class BackupPolicyTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.xml = self.root / "res/xml"
        self.xml.mkdir(parents=True)
        self.manifest = self.root / "AndroidManifest.xml"
        self.legacy = self.xml / "backup_rules.xml"
        self.modern = self.xml / "data_extraction_rules.xml"
        self.rules = "".join(f'<exclude domain="{d}" path="."/>' for d in sorted(DOMAINS))
        self.manifest.write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:allowBackup="false" android:fullBackupContent="@xml/backup_rules" android:dataExtractionRules="@xml/data_extraction_rules"/></manifest>')
        self.legacy.write_text(f"<full-backup-content>{self.rules}</full-backup-content>")
        self.modern.write_text(f"<data-extraction-rules><cloud-backup>{self.rules}</cloud-backup><device-transfer>{self.rules}</device-transfer></data-extraction-rules>")
    def tearDown(self):
        self.tmp.cleanup()
    def mutate(self, path, old, new, count=-1):
        path.write_text(path.read_text().replace(old, new, count))
    def reject(self):
        with self.assertRaises(ValueError):
            verify(self.root)
    def test_valid(self):
        self.assertTrue(verify(self.root))
    def test_legacy_missing(self):
        self.mutate(self.legacy, '<exclude domain="device_root" path="."/>', "")
        self.reject()
    def test_cloud_missing(self):
        self.mutate(self.modern, '<exclude domain="device_file" path="."/>', "", 1)
        self.reject()
    def test_transfer_missing(self):
        self.mutate(self.modern, f"<device-transfer>{self.rules}", "<device-transfer>")
        self.reject()
    def test_duplicate(self):
        self.mutate(self.legacy, "</full-backup-content>", '<exclude domain="root" path="."/></full-backup-content>')
        self.reject()
    def test_include(self):
        self.mutate(self.modern, "<exclude", "<include", 1)
        self.reject()
    def test_partial_exclude(self):
        self.mutate(self.legacy, 'path="."', 'path="settings"', 1)
        self.reject()
    def test_enabled(self):
        self.mutate(self.manifest, 'allowBackup="false"', 'allowBackup="true"')
        self.reject()
    def test_wrong_reference(self):
        self.mutate(self.manifest, "@xml/backup_rules", "@xml/other")
        self.reject()
    def test_dtd(self):
        self.legacy.write_text("<!DOCTYPE x>" + self.legacy.read_text())
        self.reject()

if __name__ == "__main__":
    unittest.main()
