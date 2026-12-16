import unittest
import xml.etree.ElementTree as ET
from emulator_smoke import point, labels, home, theme, has_destination, knowledge_destination, knowledge_search_panel, knowledge_identifier, app_failure_events, offline_settings_confirmed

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


    def test_search_panel_requires_both_labels(self):
        def screen(*texts):
            return tree("".join(f'<node package="ru.dikora.app" text="{text}"/>' for text in texts))
        self.assertTrue(knowledge_search_panel(screen("Поиск и фильтры", "Поиск по энциклопедии")))
        self.assertFalse(knowledge_search_panel(screen("Поиск и фильтры")))
        self.assertFalse(knowledge_search_panel(screen("Поиск по энциклопедии")))
        self.assertFalse(knowledge_search_panel(screen("Куда сегодня?", "Главная", "Профиль", "Поиск и фильтры", "Поиск по энциклопедии")))

    def test_identifier_requires_visible_safety_notice(self):
        def screen(*texts):
            return tree("".join(f'<node package="ru.dikora.app" text="{text}"/>' for text in texts))
        warning = "Поиск показывает совпадения в тексте, а не подтверждённое определение вида."
        self.assertTrue(knowledge_identifier(screen("Определитель", warning, "Фильтры поиска")))
        self.assertFalse(knowledge_identifier(screen("Определитель", "Фильтры поиска")))
        self.assertFalse(knowledge_identifier(screen("Определитель по признакам", "База знаний")))

    def test_app_health_matches_process_not_message(self):
        crash = "I/am_crash( 42): [0,123,ru.dikora.app,0,java.lang.VerifyError,bad]"
        anr = "I/am_anr( 42): [0,456,ru.dikora.app:worker,0,timeout]"
        unrelated = "I/am_crash( 42): [0,789,other.app,0,error,ru.dikora.app]"
        prefix = "I/am_anr( 42): [0,789,ru.dikora.application,0,timeout]"
        self.assertEqual(app_failure_events("\n".join([crash, anr, unrelated, prefix])), [crash, anr])
        self.assertEqual(app_failure_events("--------- beginning of events\n"), [])

    def test_offline_confirmation_rejects_unknown_or_enabled_radios(self):
        off = {"airplane_mode_on": "1", "wifi_on": "0", "mobile_data": "0"}
        self.assertTrue(offline_settings_confirmed(off))
        for key in off:
            for value in ("null", "", "2"):
                self.assertFalse(offline_settings_confirmed({**off, key: value}))
        self.assertFalse(offline_settings_confirmed({**off, "airplane_mode_on": "0"}))
        self.assertFalse(offline_settings_confirmed({**off, "wifi_on": "1"}))
        self.assertFalse(offline_settings_confirmed({**off, "mobile_data": "1"}))
