import unittest
import xml.etree.ElementTree as ET
from launcher_policy import A, check_launcher_intents, check_component_names


def activity():
    node = ET.Element("activity", {A + "name": ".MainActivity"})
    f = ET.SubElement(node, "intent-filter")
    ET.SubElement(f, "action", {A + "name": "android.intent.action.MAIN"})
    ET.SubElement(f, "category", {A + "name": "android.intent.category.LAUNCHER"})
    return node


class LauncherPolicyTests(unittest.TestCase):
    def test_exact_launcher(self):
        self.assertEqual(check_launcher_intents(activity()), [])

    def test_extra_filter(self):
        node = activity()
        ET.SubElement(node, "intent-filter")
        self.assertTrue(check_launcher_intents(node))

    def test_extra_action(self):
        node = activity()
        ET.SubElement(node[0], "action", {A + "name": "android.intent.action.VIEW"})
        self.assertTrue(check_launcher_intents(node))

    def test_extra_category(self):
        node = activity()
        ET.SubElement(node[0], "category", {A + "name": "android.intent.category.BROWSABLE"})
        self.assertTrue(check_launcher_intents(node))

    def test_data(self):
        node = activity()
        ET.SubElement(node[0], "data", {A + "scheme": "https"})
        self.assertTrue(check_launcher_intents(node))

    def test_duplicate_action(self):
        node = activity()
        ET.SubElement(node[0], "action", {A + "name": "android.intent.action.MAIN"})
        self.assertTrue(check_launcher_intents(node))

    def test_extra_child_attribute(self):
        node = activity()
        node[0][0].set(A + "unexpected", "true")
        self.assertTrue(check_launcher_intents(node))

    def test_component_names(self):
        app = ET.Element("application")
        app.append(activity())
        ET.SubElement(app, "service", {A + "name": ".Local"})
        self.assertEqual(check_component_names(app), [])

    def test_duplicate_names(self):
        app = ET.Element("application")
        app.append(activity())
        ET.SubElement(app, "service", {A + "name": ".MainActivity"})
        self.assertTrue(check_component_names(app))

    def test_missing_name(self):
        app = ET.Element("application")
        ET.SubElement(app, "receiver")
        self.assertTrue(check_component_names(app))


if __name__ == "__main__":
    unittest.main()
