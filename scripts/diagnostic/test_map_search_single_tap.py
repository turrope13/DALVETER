import contextlib
import io
import unittest
import xml.etree.ElementTree as ET
import map_search_single_tap as p


def node(parent, *, text="", desc="", clickable=False, bounds="[0,0][40,40]",
         pkg=p.PKG, klass="android.view.View", enabled=True, visible=True):
    return ET.SubElement(parent, "node", {"text": text, "content-desc": desc, "package": pkg,
        "bounds": bounds, "class": klass, "clickable": str(clickable).lower(),
        "enabled": str(enabled).lower(), "visible-to-user": str(visible).lower()})


def before(nested=False):
    r = ET.Element("hierarchy")
    node(r, text=p.BASE)
    node(r, desc=p.IMAGE)
    btn = node(r, desc="" if nested else p.TARGET, clickable=True, bounds="[184,0][232,48]")
    if nested:
        node(btn, desc=p.TARGET, bounds="[196,12][220,36]")
    return r


def after(*, nested=False, ready=True):
    r = ET.Element("hierarchy")
    field = node(r, klass="android.widget.EditText", desc="" if nested else p.LABEL)
    if nested:
        child = node(field)
        node(child, text=p.LABEL)
    if ready:
        node(r, text=p.READY)
    return r


class MapProbe(unittest.TestCase):
    def test_merged_and_child_labels(self):
        for nested in (True, False):
            self.assertEqual(p.tap_point(before(nested)), (208, 24))

    def test_wrong_package_not_selected(self):
        r = before()
        r[-1].set("package", "other")
        with self.assertRaises(p.ProbeError):
            p.tap_point(r)

    def test_ambiguous_disabled_and_unbounded(self):
        for attr, value in (("enabled", "false"), ("bounds", "[0,2][0,4]"), ("clickable", "false")):
            r = before()
            r[-1].set(attr, value)
            with self.assertRaises(p.ProbeError):
                p.tap_point(r)
        r = before()
        node(r, desc=p.TARGET, clickable=True)
        with self.assertRaises(p.ProbeError):
            p.tap_point(r)

    def test_clip_or_wrong_wrapper_blocks(self):
        r = before(True)
        r[-1][0].set("bounds", "[190,0][250,42]")
        with self.assertRaises(p.ProbeError):
            p.tap_point(r)
        r = before(True)
        node(r[-1], clickable=True)
        with self.assertRaises(p.ProbeError):
            p.tap_point(r)

    def run_probe(self, frames, *, blocked=None):
        taps = []
        seq = iter(frames)
        output = io.StringIO()

        def run():
            return p.probe(lambda: next(seq), lambda x, y: taps.append((x, y)), remaining=len(frames) - 1)

        with contextlib.redirect_stdout(output):
            if blocked:
                with self.assertRaisesRegex(p.ProbeError, blocked):
                    run()
                result = 2
            else:
                result = run()
        self.assertEqual(taps, [(208, 24)])
        self.assertEqual(output.getvalue().splitlines().count("MAP-DEVICE physicalTaps=1"), 1)
        if blocked:
            self.assertNotIn("MAP-DEVICE PASS", output.getvalue())
            self.assertNotIn("MAP-DEVICE FAIL", output.getvalue())
        return result, output.getvalue()

    def test_single_tap_reveals_merged_or_nested_field(self):
        for nested in (True, False):
            with self.subTest(nested=nested):
                result, output = self.run_probe([before(), after(nested=nested)])
                self.assertEqual(result, 0)
                self.assertIn("catalog_ready=true", output)

    def test_merged_exact_text_is_also_a_field_label(self):
        r = after(ready=False)
        r[0].set("content-desc", "")
        r[0].set("text", p.LABEL)
        self.assertEqual(self.run_probe([before(), r])[0], 0)

    def test_identified_field_does_not_require_catalog_ready(self):
        r = after(ready=False)
        r[0].set("text", p.READY)
        node(r[0], text=p.READY)
        result, output = self.run_probe([before(), r])
        self.assertEqual(result, 0)
        self.assertIn("catalog_ready=false", output)

    def test_still_closed_fails_with_no_retry(self):
        self.assertEqual(self.run_probe([before(), before()])[0], 1)

    def test_ambiguous_marker_elsewhere_never_identifies_unrelated_edit(self):
        for marker in (p.LABEL, p.READY, p.HIDE, None):
            with self.subTest(marker=marker):
                r = before()
                node(r, klass="android.widget.EditText", text="Другое поле")
                if marker:
                    node(r, text=marker)
                self.run_probe([before(), r], blocked="query-identity-missing")

    def test_marker_alone_is_indeterminate(self):
        r = before()
        node(r, text=p.READY)
        self.run_probe([before(), r], blocked="query-identity-missing")

    def test_ambiguous_two_associated_fields_blocks(self):
        r = after(nested=True)
        node(r, klass="android.widget.EditText", desc=p.LABEL)
        self.run_probe([before(), r], blocked="query-identity-ambiguous")

    def test_disabled_hidden_empty_or_foreign_edit_does_not_count(self):
        for attr, value in (("enabled", "false"), ("visible-to-user", "false"),
                            ("bounds", "[4,4][4,4]"), ("package", "other")):
            with self.subTest(attr=attr):
                r = after()
                r[0].set(attr, value)
                self.run_probe([before(), r], blocked="query-identity-missing")

    def test_invalid_association_paths_do_not_count(self):
        for mode in ("foreign", "nested-editor", "hidden", "nonexact"):
            with self.subTest(mode=mode):
                r = after(nested=True)
                branch = r[0][0]
                label = branch[0]
                if mode == "foreign":
                    branch.set("package", "other")
                elif mode == "nested-editor":
                    branch.set("class", "android.widget.EditText")
                    branch.set("enabled", "false")
                elif mode == "hidden":
                    label.set("visible-to-user", "false")
                else:
                    label.set("text", p.LABEL + ".")
                self.run_probe([before(), r], blocked="query-identity-missing")

    def test_unknown_screen_is_not_a_confirmed_fail(self):
        r = before()
        r.remove(r[0])
        self.run_probe([before(), r], blocked="query-identity-missing")

    def test_confirmed_wrong_dialog_fails(self):
        for label in p.ALT:
            r = ET.Element("hierarchy")
            node(r, text=label)
            self.assertEqual(self.run_probe([before(), r])[0], 1)

    def test_conflicting_dialog_and_query_blocks(self):
        r = after()
        node(r, text=p.ALT[0])
        self.run_probe([before(), r], blocked="query-identity-ambiguous")

    def test_already_open_or_wrong_starter_never_taps(self):
        for frame in (after(), before()):
            if len(frame) == 3:
                frame.remove(frame[0])
            with self.assertRaises(p.ProbeError):
                p.probe(lambda: frame, lambda *_: self.fail("unsafe tap"))

if __name__ == "__main__":
    unittest.main()
