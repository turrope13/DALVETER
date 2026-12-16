import unittest
import xml.etree.ElementTree as ET
from emulator_smoke import point, labels, home, theme, has_destination

def tree(body):
    return ET.fromstring("<hierarchy>" + body + "</hierarchy>")

class SmokeSelectorTests(unittest.TestCase):
    def test_clickable_parent(self):
        root = tree('<node package="ru.dikora.app" clickable="true" enabled="true" bounds="[10,20][30,60]"><node package="ru.dikora.app" text="Профиль"/></node>')
        self.assertEqual(point(root, "Профиль"), (20, 40))
    def test_ignore_other_packages(self):
        root = tree('<node package="android" clickable="true" enabled="true" text="Профиль" bounds="[0,0][100,100]"/>')
        self.assertIsNone(point(root, "Профиль"))
        self.assertEqual(labels(root), set())
    def test_ambiguous_label_fails(self):
        root = tree(''.join(f'<node package="ru.dikora.app" clickable="true" enabled="true" text="Профиль" bounds="[{i},0][{i+10},10]"/>' for i in (0,20)))
        with self.assertRaises(AssertionError):
            point(root, "Профиль")
    def test_theme_requires_state(self):
        root = tree('<node package="ru.dikora.app" checkable="true" checked="true"><node package="ru.dikora.app" text="Тёмная тема"/></node>')
        self.assertTrue(theme(root, True))
        self.assertFalse(theme(root, False))
    def test_home_requires_tabs_and_heading(self):
        root = tree(''.join(f'<node package="ru.dikora.app" text="{s}"/>' for s in ("Куда сегодня?", "Главная", "Профиль")))
        self.assertTrue(home(root))
        self.assertFalse(home(tree('<node package="ru.dikora.app" text="Главная"/>')))
    def test_destination_requires_content(self):
        self.assertFalse(has_destination(tree('<node package="ru.dikora.app" text="Карта"/>'), "Маршруты"))
        self.assertTrue(has_destination(tree('<node package="ru.dikora.app" text="Маршруты"/>'), "Маршруты"))
        self.assertFalse(has_destination(tree('<node package="android" text="Маршруты"/>'), "Маршруты"))
    def test_home_is_not_a_destination(self):
        root = tree(''.join(f'<node package="ru.dikora.app" text="{s}"/>' for s in ("Куда сегодня?", "Главная", "Профиль", "Маршруты")))
        self.assertFalse(has_destination(root, "Маршруты"))
