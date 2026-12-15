import unittest
import xml.etree.ElementTree as ET
from manifest_policy import check,A

def fixture():
    return ET.fromstring('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application android:allowBackup="false" android:usesCleartextTraffic="false"><activity android:name=".MainActivity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><service android:name=".Local" android:exported="false"/></application></manifest>')
class ManifestTests(unittest.TestCase):
    def test_expected(self):
        self.assertEqual(check(fixture()),[])
    def test_export(self):
        r=fixture();r.find("application/service").set(A+"exported","true");self.assertTrue(check(r))
    def test_backup(self):
        r=fixture();r.find("application").set(A+"allowBackup","true");self.assertTrue(check(r))
    def test_cleartext(self):
        r=fixture();r.find("application").set(A+"usesCleartextTraffic","true");self.assertTrue(check(r))
    def test_reparent(self):
        r=fixture();r.find("application/activity").set(A+"allowTaskReparenting","true");self.assertTrue(check(r))
    def test_implicit_export(self):
        r=fixture();r.find("application/service").attrib.pop(A+"exported");self.assertTrue(check(r))
if __name__=="__main__":
    unittest.main()
