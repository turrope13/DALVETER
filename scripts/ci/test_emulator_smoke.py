import unittest
import xml.etree.ElementTree as ET
from emulator_smoke import point, labels, home, theme, has_destination, knowledge_destination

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

    def test_knowledge_requires_visible_catalogue_content(self):
        def screen(*texts, package="ru.dikora.app"):
            return tree("".join(f'<node package="{package}" text="{text}"/>' for text in texts))

        self.assertTrue(knowledge_destination(screen("База знаний", "Определитель по признакам")))
        self.assertFalse(knowledge_destination(screen("Знания")))
        self.assertFalse(knowledge_destination(screen("Поиск по энциклопедии")))
        self.assertFalse(knowledge_destination(screen("База знаний")))
        self.assertFalse(knowledge_destination(screen("База знаний", "Определитель по признакам", package="android")))
        self.assertFalse(knowledge_destination(screen("Куда сегодня?", "Главная", "Профиль", "База знаний", "Определитель по признакам")))

class SmokeOfflineTests(unittest.TestCase):
    def run_offline(self, settings, ticks):
        import json
        import tempfile
        from pathlib import Path
        from unittest.mock import patch
        import emulator_smoke as smoke

        def adb(*args, **kwargs):
            return settings[args[-1]] if args[1:3] == ("settings", "get") else b""

        with tempfile.TemporaryDirectory() as folder:
            directory = Path(folder)
            with patch.object(smoke, "OUT", directory), patch.object(smoke, "adb", adb), \
                 patch.object(smoke.time, "monotonic", side_effect=ticks), patch.object(smoke.time, "sleep"):
                if settings == {"airplane_mode_on": b"1", "wifi_on": b"0", "mobile_data": b"0"}:
                    smoke.configure_offline()
                else:
                    with self.assertRaisesRegex(AssertionError, "Offline settings not confirmed"):
                        smoke.configure_offline()
            return json.loads((directory / "offline-settings.json").read_text())

    def test_failed_radio_check_retains_values_without_certifying_offline(self):
        settings = {"airplane_mode_on": b"1", "wifi_on": b"0", "mobile_data": b"null"}
        self.assertEqual(self.run_offline(settings, [0, 1, 31]), {
            "confirmed": False, "airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "null"
        })

    def test_offline_requires_all_three_disabled_settings(self):
        settings = {"airplane_mode_on": b"1", "wifi_on": b"0", "mobile_data": b"0"}
        self.assertEqual(self.run_offline(settings, [0, 1]), {
            "confirmed": True, "airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"
        })


class SmokeGestureGeometryTests(unittest.TestCase):
    def test_both_edges_and_override_size(self):
        from emulator_smoke import edge_swipe_arguments
        display = "Physical size: 720x1280\nOverride size: 1080x2400"
        self.assertEqual(edge_swipe_arguments(display, "left"), ("4", "1200", "360", "1200", "340"))
        self.assertEqual(edge_swipe_arguments(display, "right"), ("1075", "1200", "720", "1200", "340"))

    def test_unknown_dimensions_or_edge_do_not_inject(self):
        from emulator_smoke import edge_swipe_arguments
        for display, edge in (("", "left"), ("Physical size: 0x0", "left"), ("Physical size: 1080x2400", "middle")):
            with self.subTest(display=display, edge=edge), self.assertRaises(ValueError):
                edge_swipe_arguments(display, edge)
