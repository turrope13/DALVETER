import json
import unittest

from safety_editor_geometry import assess_editor_bounds, describe_blocking_upper_layers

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


class SafetyUpperLayerDiagnosticTest(unittest.TestCase):
    def describe(self, frame, dump, ime=()):
        return describe_blocking_upper_layers(EDITOR, DISPLAY, [(frame, dump)], ime)["observations"][0]

    def test_ime_frame_overlaps_but_touchable_and_inset_do_not(self):
        e = self.describe(DISPLAY, """
  mAttrs={(0,0)(fillxfill) ty=INPUT_METHOD fl=8}
  isOnScreen=true
  mViewVisibility=0x0 mHaveFrame=true
  touchable region=SkRegion((0,1200,1000,2000))
""", ((0, 1200, 1000, 2000),))
        self.assertEqual(e["kind"], "ime")
        self.assertTrue(e["reported_on_screen"])
        self.assertEqual(e["reported_view_visibility"], "visible")
        self.assertEqual(e["frame_overlap_editor_permille"], 1000)
        self.assertFalse(e["any_reported_touchable_rect_intersects_editor"])
        self.assertEqual(e["display_ime_inset_overlap_editor_permille"], 0)
        self.assertTrue(e["display_ime_inset_inside_reported_frame"])

    def test_other_overlay_real_touch_region_intersects_editor(self):
        e = self.describe((200, 1000, 500, 1400), """
  mAttrs={(0,0) ty=2038}
  touchable region=SkRegion((200,1000,300,1200)(350,1050,500,1150))
""", ((0, 1200, 1000, 2000),))
        self.assertEqual(e["kind"], "application_overlay")
        self.assertEqual(e["frame_overlap_editor_permille"], 500)
        self.assertIsNone(e["reported_on_screen"])
        self.assertTrue(e["any_reported_touchable_rect_intersects_editor"])
        self.assertEqual(e["max_reported_touchable_rect_overlap_editor_permille"], 166)
        self.assertIsNone(e["display_ime_inset_overlap_editor_permille"])

    def test_unknown_type_and_ambiguous_region_do_not_leak_or_imply_no_overlap(self):
        e = self.describe(DISPLAY, """
  mAttrs={com.sensitive.identity ty=SECRET_TITLE}
  isOnScreen=true
  isOnScreen=false
  touchable region=unexpected sensitive syntax
""")
        self.assertEqual(e["kind"], "unknown")
        self.assertIsNone(e["reported_on_screen"])
        self.assertEqual(e["touchable_status"], "unknown")
        self.assertIsNone(e["any_reported_touchable_rect_intersects_editor"])
        self.assertNotIn("sensitive", json.dumps(e))
        self.assertNotIn("SECRET_TITLE", json.dumps(e))

    def test_distinguishes_empty_absent_ambiguous_and_outside_regions(self):
        for suffix, expected, intersects in (
            ("", "absent", None),
            ("  touchable region=SkRegion()", "reported_empty", False),
            ("  touchable region=SkRegion((-1,0,100,200))", "unknown", None),
            ("  touchable region=SkRegion()\n  touchable region=SkRegion()", "unknown", None),
        ):
            with self.subTest(suffix=suffix):
                e = self.describe(DISPLAY, "  mAttrs={ty=2011}\n" + suffix)
                self.assertEqual(e["touchable_status"], expected)
                self.assertEqual(e["any_reported_touchable_rect_intersects_editor"], intersects)

    def test_does_not_link_separate_ime_dialog_to_display_ime_inset(self):
        e = self.describe(DISPLAY, " mAttrs={ty=2012}\n mViewVisibility=0x4", ((0, 1000, 1000, 2000),))
        self.assertEqual(e["kind"], "ime_dialog")
        self.assertEqual(e["reported_view_visibility"], "invisible")
        self.assertIsNone(e["display_ime_inset_overlap_editor_permille"])

    def test_emits_only_intersecting_layers_and_bounds_observation_count(self):
        r = describe_blocking_upper_layers(EDITOR, DISPLAY,
            [((0, 0, 1000, 1000), "")] + [(DISPLAY, "")] * 10, ())
        self.assertEqual(r["intersecting_frame_count"], 10)
        self.assertEqual(len(r["observations"]), 8)
        self.assertTrue(r["truncated"])
