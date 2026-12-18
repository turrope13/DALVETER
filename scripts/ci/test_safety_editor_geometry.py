import json
import unittest

from safety_editor_geometry import assess_editor_bounds

DISPLAY = (0, 0, 1000, 2000)
FRAME = (100, 200, 900, 1700)
EDITOR = (200, 1000, 800, 1200)


class SafetyEditorGeometryTest(unittest.TestCase):
    def assess(self, editor=EDITOR, frame=FRAME, display=DISPLAY,
               upper=(), bars=(), ime=(), focused=False, owns_ime=False):
        return assess_editor_bounds(editor, frame, display, upper, bars, ime, focused, owns_ime)

    def test_safe_geometry_is_not_focus_authorization(self):
        safe, report = self.assess()
        self.assertTrue(safe)
        self.assertFalse(report["editor_focused"])
        self.assertFalse(report["ime_target_matches_focused_window"])
        self.assertEqual(report["editor_bounds_permille"], [200, 500, 800, 600])

    def test_post_tap_ime_overlap_blocks_even_if_focused_and_owned(self):
        safe, report = self.assess(ime=((0, 1100, 1000, 2000),), focused=True, owns_ime=True)
        self.assertFalse(safe)
        self.assertEqual(report["reasons"], ["ime_intersects_editor"])
        self.assertEqual(report["ime_bounds_permille"], [[0, 550, 1000, 1000]])

    def test_frame_resize_and_ime_overlap_are_both_recorded(self):
        safe, report = self.assess(frame=(100, 200, 900, 1100), ime=((0, 1100, 1000, 2000),))
        self.assertFalse(safe)
        self.assertEqual(report["reasons"], ["outside_focused_frame", "ime_intersects_editor"])

    def test_crossing_display_is_distinct_from_window(self):
        safe, report = self.assess(editor=(200, 1000, 1001, 1200))
        self.assertFalse(safe)
        self.assertEqual(report["reasons"], ["outside_focused_frame", "outside_display"])

    def test_system_bar_and_upper_window_are_separate(self):
        safe, report = self.assess(upper=((200, 1000, 300, 1200),),
                                   bars=((700, 1000, 800, 1200),))
        self.assertFalse(safe)
        self.assertEqual(report["reasons"], ["upper_window_intersects_editor", "system_bar_intersects_editor"])

    def test_touching_ime_boundary_does_not_intersect(self):
        safe, report = self.assess(ime=((0, 1200, 1000, 2000),), focused=True, owns_ime=True)
        self.assertTrue(safe)
        self.assertEqual(report["reasons"], [])

    def test_unmeasurable_inset_and_invalid_display_fail_closed(self):
        safe, report = self.assess(ime=((100, 1200, 100, 2000),))
        self.assertFalse(safe)
        self.assertEqual(report["reasons"], ["ime_geometry_unconfirmed"])
        self.assertEqual(self.assess(display=(0, 0, 0, 0)),
                         (False, {"sample": "unconfirmed", "reasons": ["invalid_display"]}))

    def test_schema_has_no_raw_identity_or_user_content(self):
        _, report = self.assess()
        self.assertEqual(set(report), {"sample", "own_focused_window_verified",
                         "editor_focused", "ime_target_matches_focused_window",
                         "ime_visible_count", "editor_bounds_permille", "focused_frame_permille",
                         "ime_bounds_permille", "reasons"})
        self.assertIsInstance(json.dumps(report), str)
