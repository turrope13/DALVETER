import unittest
import xml.etree.ElementTree as ET

from backup_saf_preview import APP, SYSTEM, button

def tree(package, enabled, label):
    root = ET.Element("hierarchy")
    parent = ET.SubElement(root, "node", package=package, enabled=enabled,
                           clickable="true", bounds="[0,0][50,50]")
    ET.SubElement(parent, "node", package=package, text=label, enabled=enabled,
                  clickable="false", bounds="[1,1][49,49]")
    return root

class BackupSafSelectorTest(unittest.TestCase):
    def test_compose_merged_label(self):
        label = "Резервное копирование"
        ui = tree(APP, "true", label + ", Создать или проверить архив")
        self.assertEqual(button(ui, {APP}, label), (25, 25))

    def test_disabled_action_is_not_tappable(self):
        label = "Восстановить из архива (временно отключено)"
        ui = tree(APP, "false", label)
        self.assertIsNone(button(ui, {APP}, label))
        self.assertIsNotNone(button(ui, {APP}, label, enabled=False))

    def test_app_cannot_impersonate_system_picker(self):
        label = "DALVETER-SAF-SYNTHETIC.dikora"
        self.assertIsNone(button(tree(APP, "true", label), SYSTEM, label))
        self.assertIsNotNone(button(tree("com.google.android.documentsui", "true", label), SYSTEM, label))
