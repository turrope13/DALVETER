import unittest
import xml.etree.ElementTree as ET
from unittest.mock import patch

import map_offline_point_smoke as target

class OfflineMapSmokeTest(unittest.TestCase):
    def test_editor_uses_app_and_editable_ancestor(self):
        xml=ET.fromstring('<hierarchy><node package="external" class="android.widget.EditText" enabled="true" bounds="[0,0][50,50]" text="Название *"/><node package="ru.dikora.app" class="android.widget.EditText" enabled="true" bounds="[100,100][300,200]"><node package="ru.dikora.app" text="Название *"/></node></hierarchy>')
        self.assertEqual(target.editor_point(xml,"Название *"),(200,150))
        self.assertIsNone(target.editor_point(xml,"Широта"))
    def test_persisted_synthetic_coordinates_and_nonempty_id(self):
        def response(*args):
            if args[-1]=="pwd":
                return b"/data/user/0/ru.dikora.app"
            return b'<map><string name="saved_places">[{"id":"X","name":"DV-SMOKE-DATELINE","latitude":64.5,"longitude":179.75}]</string></map>'
        with patch.object(target.smoke,"adb",side_effect=response):
            self.assertEqual(target.saved_record()["id"],"X")
    def test_radio_result_fails_if_wifi_is_on(self):
        def response(*args):
            return b"1" if args[-1] in ("wifi_on","airplane_mode_on") else b"0"
        with patch.object(target.smoke,"adb",side_effect=response):
            with self.assertRaisesRegex(AssertionError,"Missing offline flags"):
                target.radios()
