import unittest
import xml.etree.ElementTree as ET

import control_center_theme_device_smoke as subject

APP = "ru.dikora.app"

def tree(*nodes):
    root = ET.Element("hierarchy")
    root.extend(nodes)
    return root

def node(**attrs):
    return ET.Element("node", {"package": APP, "bounds": "[20,80][1060,300]", **attrs})

def switch(checked="false", label=subject.SWITCH, **attrs):
    return node(**{"class":"android.widget.Switch", "text":label, "checked":checked,
                   "checkable":"true", "clickable":"true", "enabled":"true", "focusable":"true", **attrs})

class ControlCenterThemeDeviceSelectorsTest(unittest.TestCase):
    def test_named_checkable_switch_must_be_single_and_present(self):
        n = switch("true")
        self.assertIs(subject.theme_switch(tree(n)), n)
        generic = switch("true", label="", **{"class":"android.view.View", "content-desc":subject.SWITCH})
        self.assertIs(subject.theme_switch(tree(generic)), generic)
        self.assertEqual(subject.left_label_area_tap(n), (280,190))
        with self.assertRaisesRegex(AssertionError, "More than one visible Android node"):
            subject.theme_switch(tree(n,switch("false")))
        with self.assertRaisesRegex(AssertionError, "not on the focusable checked control"):
            subject.theme_switch(tree(node(text=subject.SWITCH),switch(label="")))
        with self.assertRaisesRegex(AssertionError, "lacks checked state"):
            subject.theme_switch(tree(switch(checked="")))
        self.assertIsNone(subject.theme_switch(tree(switch(label=""))))

    def test_no_hidden_target_or_action_prefix_guess(self):
        self.assertIsNone(subject.theme_switch(tree(switch(bounds="[2,2][2,2]"))))
        with self.assertRaisesRegex(AssertionError, "bounds too small"):
            subject.left_label_area_tap(switch(bounds="[100,80][300,300]"))
        settings = node(text="Центр управления, Приватность и диагностика хранилищ")
        self.assertTrue(subject.named(settings, "Центр управления"))
        self.assertFalse(subject.named(settings, "Центр"))
        self.assertIsNone(subject.named_point(tree(settings), "Центр управления"))
        settings.set("clickable","true")
        settings.set("enabled","true")
        self.assertEqual(subject.named_point(tree(settings), "Центр управления"), (540,190))
        duplicate = node(text="Центр управления",clickable="true",enabled="true",bounds="[20,330][1060,410]")
        with self.assertRaisesRegex(AssertionError, "Ambiguous"):
            subject.named_point(tree(settings, duplicate), "Центр управления")

    def test_scroll_starts_and_ends_inside_actual_view(self):
        screen = node(**{"class":"android.widget.ScrollView", "scrollable":"true", "bounds":"[0,66][1080,1699]"})
        scroller = node(**{"class":"android.widget.HorizontalScrollView", "scrollable":"true", "bounds":"[20,240][1060,450]"})
        for axis, n in [("x",scroller),("y",screen)]:
            x1, y1, x2, y2 = subject.swipe_coordinates(tree(screen,scroller),axis)
            left, top, right, bottom = subject.rect(n)
            self.assertTrue(left < x1 < right and left < x2 < right)
            self.assertTrue(top < y1 < bottom and top < y2 < bottom)
        with self.assertRaisesRegex(AssertionError, "refusing a blind swipe"):
            subject.swipe_coordinates(tree(node()),"y")

if __name__ == "__main__":
    unittest.main()
