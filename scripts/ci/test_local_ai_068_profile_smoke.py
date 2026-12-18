import unittest
from xml.etree import ElementTree as ET

import local_ai_068_profile_smoke as smoke
from android_ui_geometry import Rect


class ProfileAiContractTests(unittest.TestCase):
    sample = """
    Window #0 Window{1a0 u0 NavigationBar0}:
      Frames: parent=[0,0][1080,1920] frame=[0,1860][1080,1920]
    Window #1 Window{a82b0 u0 ru.dikora.app/.MainActivity}:
      Frames: parent=[0,0][1080,1920] display=[0,0][1080,1920] frame=[0,0][1080,1920]
      InsetsSource id=1 type=statusBars frame=[0,0][1080,54] visible=true
      InsetsSource id=2 type=navigationBars frame=[0,1860][1080,1920] visible=true
    """

    def test_display_focus_selects_exact_matching_window_and_bars(self):
        token = smoke.current_focus("mCurrentFocus=Window{a82b0 u0 ru.dikora.app/.MainActivity}")
        self.assertEqual(("a82b0", Rect(0, 0, 1080, 1920),
                          (Rect(0, 0, 1080, 54), Rect(0, 1860, 1080, 1920))),
                         smoke.measured_system(self.sample, token))

    def test_foreign_focus_stops(self):
        with self.assertRaisesRegex(smoke.Blocked, "foreign_or_unconfirmed_focus"):
            smoke.current_focus("mCurrentFocus=Window{a82b0 u0 com.android.systemui/.Foreign}")

    def test_ambiguous_visible_bars_stop(self):
        with self.assertRaisesRegex(smoke.Blocked, "system_bar_geometry_unavailable"):
            smoke.measured_system(
                self.sample + "InsetsSource id=3 type=navigationBars frame=[0,1850][1080,1920] visible=true",
                "a82b0")

    def test_duplicate_labels_under_one_action_are_normalized(self):
        r = ET.fromstring('<hierarchy><node package="ru.dikora.app" enabled="true" '
                          'clickable="true" content-desc="Профиль"><node package="ru.dikora.app" '
                          'enabled="true" text="Профиль"/></node></hierarchy>')
        self.assertTrue(smoke.exact_target(r, "Профиль"))
        self.assertEqual({"Профиль"}, smoke.smoke.labels(r))
        self.assertEqual(1, smoke.LAST["clickable_ancestor_count"])

    def test_two_independent_clickable_targets_stop(self):
        n = '<node package="ru.dikora.app" enabled="true" clickable="true" text="Профиль"/>'
        r = ET.fromstring("<hierarchy>" + n + n + "</hierarchy>")
        with self.assertRaisesRegex(smoke.Blocked, "ambiguous_semantic_anchor"):
            smoke.exact_target(r, "Профиль")


if __name__ == "__main__":
    unittest.main()
