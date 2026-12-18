import unittest
import xml.etree.ElementTree as ET

import local_ai_device_smoke as local_ai

from android_ui_geometry import Rect, plan


APP = "ru.dikora.app"
WINDOW = Rect(0, 0, 1080, 1920)
NAV = Rect(0, 1699, 1080, 1920)
STATUS = Rect(0, 0, 1080, 54)


def node(children="", *, bounds="[0,0][1080,1920]", package=APP, extra=""):
    return f'<node package="{package}" bounds="{bounds}" enabled="true" {extra}>{children}</node>'


def row(label, bounds, extra=""):
    return node(bounds=bounds, extra=f'text="{label}" {extra}')


def scroller(children, *, clazz="android.widget.ScrollView"):
    return node(children, bounds="[0,0][1080,1854]", extra=f'class="{clazz}" scrollable="true"')


def home(children):
    return "<hierarchy>" + node(children + row("Главная", "[0,1699][540,1854]")) + "</hierarchy>"


def run(xml, *, focus=APP, forbidden=(STATUS, NAV), previous=None, window=WINDOW):
    return plan(xml, app=APP, focus=focus, forbidden=forbidden, window=window,
                label="Все разделы DALVETER", previous=previous)


class GeometryTests(unittest.TestCase):
    def setUp(self):
        self.home = home(scroller(row("Погода", "[10,350][1000,500]")))

    def test_scroll_starts_between_measured_status_and_bottom_navigation(self):
        action = run(self.home)
        self.assertEqual("swipe", action.kind)
        self.assertTrue(54 < action.points[1][1] < action.points[0][1] < 1699)
        self.assertEqual(action.points[0][0], action.points[1][0])

    def test_exact_nested_label_resolves_through_clickable_ancestor(self):
        nested = node(row("Все разделы DALVETER", "[120,500][700,590]"),
                      bounds="[85,465][1000,650]", extra='clickable="true"')
        decoy = row("Все разделы DALVETER / копия", "[85,720][900,800]", 'clickable="true"')
        action = run(home(scroller(nested + decoy)))
        self.assertEqual(("tap", ((410, 545),)), (action.kind, action.points))

    def test_foreign_focus_blocks_stale_app_tree(self):
        action = run(self.home, focus="com.android.systemui")
        self.assertEqual(("stop", "foreign_focus", ()), (action.kind, action.reason, action.points))

    def test_mixed_window_blocks_gesture(self):
        hijack = node(package="com.android.systemui", bounds="[0,90][1080,300]")
        action = run(home(scroller(row("Погода", "[10,350][1000,500]")) + hijack))
        self.assertEqual("mixed_window", action.reason)

    def test_ambiguous_exact_matches_never_scroll(self):
        a = row("Все разделы DALVETER", "[120,500][700,590]", 'clickable="true"')
        b = a.replace("[120,500][700,590]", "[120,700][700,790]")
        action = run(home(scroller(a + b)))
        self.assertEqual(("stop", "ambiguous_target"), (action.kind, action.reason))

    def test_visible_but_inert_target_never_scrolls(self):
        action = run(home(scroller(row("Все разделы DALVETER", "[120,500][700,590]"))))
        self.assertEqual("target_not_clickable", action.reason)

    def test_multiple_scrollers_and_missing_scroller_stop(self):
        s = scroller(row("Погода", "[10,350][1000,500]"))
        self.assertEqual("ambiguous_scroll_container", run(home(s + s)).reason)
        self.assertEqual("absent_scroll_container", run(home("")).reason)

    def test_partial_overlay_is_not_routed_around(self):
        action = run(self.home, forbidden=(STATUS, NAV, Rect(420, 400, 690, 650)))
        self.assertEqual("scroll_container_obstructed", action.reason)

    def test_no_progress_and_changed_but_target_absent_cannot_swipe_again(self):
        prev = run(self.home)
        self.assertEqual("no_progress", run(self.home, previous=prev).reason)
        moved = self.home.replace("[10,350][1000,500]", "[10,300][1000,450]")
        self.assertEqual("target_absent_after_swipe", run(moved, previous=prev).reason)

    def test_one_successful_scroll_can_reveal_target(self):
        target = row("Все разделы DALVETER", "[120,1300][700,1390]", 'clickable="true"')
        self.assertEqual("tap", run(home(scroller(target)), previous=run(self.home)).kind)

    def test_clips_window_independently_of_tree_bounds(self):
        action = run(self.home, window=Rect(0, 300, 1080, 1490))
        self.assertTrue(300 < action.points[1][1] < action.points[0][1] < 1490)

    def test_click_region_entirely_in_bottom_tab_is_rejected(self):
        target = row("Все разделы DALVETER", "[120,1710][700,1800]", 'clickable="true"')
        self.assertEqual("target_obstructed", run(home(target)).reason)

    def test_unverified_generic_scroller_stops(self):
        fixture = home(scroller(row("Погода", "[10,350][1000,500]"), clazz="android.view.View"))
        self.assertEqual("unverified_scroll_axis", run(fixture).reason)


class WindowReceiptTests(unittest.TestCase):
    dump = """
    mCurrentFocus=Window{a82b0 u0 ru.dikora.app/ru.dikora.app.MainActivity}
    Window #0 Window{130db u0 NavigationBar0}:
      Frames: parent=[0,0][1080,1920] frame=[0,1860][1080,1920]
    Window #1 Window{a82b0 u0 ru.dikora.app/ru.dikora.app.MainActivity}:
      Frames: parent=[0,0][1080,1920] display=[0,0][1080,1920] frame=[0,0][1080,1920] last=[0,0][1080,1920]
        InsetsSource id=1 type=statusBars frame=[0,0][1080,54] visible=true
        InsetsSource id=2 type=navigationBars frame=[0,1860][1080,1920] visible=true
    """

    def test_selects_focused_frame_not_navigation_window(self):
        token, window, bars = local_ai.measured_system(self.dump)
        self.assertEqual(("a82b0", WINDOW, (STATUS, Rect(0, 1860, 1080, 1920))),
                         (token, window, bars))

    def test_alternate_or_duplicate_system_bar_will_not_guess(self):
        duplicate = "InsetsSource id=3 type=navigationBars frame=[0,1830][1080,1920] visible=true"
        with self.assertRaisesRegex(local_ai.Blocked, "system_bar_geometry_unavailable"):
            local_ai.measured_system(self.dump + duplicate)

    def test_stale_app_window_with_foreign_focus_blocks(self):
        dump = self.dump.replace("mCurrentFocus=Window{a82b0 u0 ru.dikora.app/",
                                 "mCurrentFocus=Window{a82b0 u0 com.android.systemui/")
        with self.assertRaisesRegex(local_ai.Blocked, "foreign_or_unconfirmed_focus"):
            local_ai.measured_system(dump)

    def test_app_tab_exclusion_uses_both_measured_action_ancestors(self):
        main = node(row("Главная", "[30,1710][170,1770]"),
                    bounds="[0,1699][216,1854]", extra='clickable="true"')
        profile = node(row("Профиль", "[890,1710][1040,1770]"),
                       bounds="[864,1700][1080,1854]", extra='clickable="true"')
        tree = ET.fromstring("<hierarchy>" + node(main + profile) + "</hierarchy>")
        self.assertEqual(Rect(0, 1699, 1080, 1860),
                         local_ai.home_tab_strip(tree, WINDOW, (STATUS, Rect(0, 1860, 1080, 1920))))
        tree.find(".//node[@text='Профиль']").set("text", "План")
        with self.assertRaisesRegex(local_ai.Blocked, "app_tab_geometry_unavailable"):
            local_ai.home_tab_strip(tree, WINDOW, (STATUS, Rect(0, 1860, 1080, 1920)))


if __name__ == "__main__":
    unittest.main()
