import contextlib
import io
import unittest
import xml.etree.ElementTree as ET
import map_search_single_tap as p


def node(parent, *, text="", desc="", clickable=False, bounds="[0,0][40,40]",
         pkg=p.PKG, klass="android.view.View", enabled=True):
    return ET.SubElement(parent, "node", {"text": text, "content-desc": desc, "package": pkg,
        "bounds": bounds, "class": klass, "clickable": str(clickable).lower(), "enabled": str(enabled).lower()})


def before(nested=False):
    r = ET.Element("hierarchy")
    node(r, text=p.BASE)
    node(r, desc=p.IMAGE)
    btn = node(r, desc="" if nested else p.TARGET, clickable=True, bounds="[184,0][232,48]")
    if nested:
        node(btn, desc=p.TARGET, bounds="[196,12][220,36]")
    return r


def after():
    r = ET.Element("hierarchy")
    node(r, klass="android.widget.EditText")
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

    def run_probe(self, frames):
        taps = []
        seq = iter(frames)
        with contextlib.redirect_stdout(io.StringIO()):
            result = p.probe(lambda: next(seq), lambda x,y: taps.append((x,y)), remaining=len(frames)-1)
        self.assertEqual(taps, [(208, 24)])
        return result

    def test_single_tap_reveals_field(self):
        self.assertEqual(self.run_probe([before(), after()]), 0)

    def test_still_closed_fails_with_no_retry(self):
        self.assertEqual(self.run_probe([before(), before()]), 1)

    def test_unchanged_unrelated_field_or_wrong_dialog_fails(self):
        for label in (None, p.ALT[0], p.ALT[1]):
            r = after()
            if label:
                node(r, text=label)
            else:
                r.remove(r[-1])
            self.assertEqual(self.run_probe([before(), r]), 1)

    def test_already_open_or_wrong_starter_never_taps(self):
        for frame in (after(), before()):
            if len(frame) == 3:
                frame.remove(frame[0])
            with self.assertRaises(p.ProbeError):
                p.probe(lambda: frame, lambda *_: self.fail("unsafe tap"))

if __name__ == "__main__":
    unittest.main()
