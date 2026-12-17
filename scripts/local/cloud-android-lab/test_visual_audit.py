import csv
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from PIL import Image
from visual_audit import WIDTHS, SCALES, SCENARIOS, audit, different


class VisualAuditTest(unittest.TestCase):
    def test_pixel_and_alpha_changes_are_not_ignored(self):
        one = Image.new("RGBA", (2, 2), (2, 4, 6, 255))
        self.assertFalse(different(one, one.copy()))
        two = one.copy()
        two.putpixel((0, 0), (3, 4, 6, 255))
        self.assertTrue(different(one, two))
        two.putpixel((0, 0), (2, 4, 6, 254))
        self.assertTrue(different(one, two))

    def test_blank_wrong_dimensions_and_text_clipping_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            for scenario in SCENARIOS:
                with (folder / f"{scenario}.tsv").open("w", newline="") as f:
                    table = csv.writer(f, delimiter="\t")
                    table.writerow(["width", "height", "scale", "texts", "overflow"])
                    for w, h in WIDTHS.items():
                        for scale in SCALES:
                            table.writerow([w, h, scale, 5, 0])
                            im = Image.new("RGB", (w, h))
                            im.putpixel((2, 2), (255, 0, 0))
                            im.save(folder / f"{scenario}-{w}-{scale}.png")
            self.assertEqual([], audit(folder)["failures"])
            self.assertEqual([], audit(folder, folder)["changed_frames"])
            Image.new("RGB", (1, 1)).save(folder / "field-light-320-100.png")
            (folder / "home-dark.tsv").write_text("width\theight\tscale\ttexts\toverflow\n320\t640\t100\t5\t1\n")
            bad = audit(folder)["failures"]
            self.assertTrue(any("wrong format or dimensions" in error for error in bad))
            self.assertTrue(any("uniform frame" in error for error in bad))
            self.assertTrue(any("text overflow" in error for error in bad))
            self.assertTrue(any("incomplete TSV matrix" in error for error in bad))

    def test_alpha_only_change_is_not_a_valid_full_window_capture(self):
        widths = {w: 8 for w in range(8, 14)}
        with tempfile.TemporaryDirectory() as tmp, patch.multiple(
            "visual_audit", WIDTHS=widths, SCENARIOS=("home-dark",)
        ):
            folder = Path(tmp)
            baseline = folder / "baseline"
            baseline.mkdir()
            with (folder / "home-dark.tsv").open("w", newline="", encoding="utf-8") as f:
                table = csv.writer(f, delimiter="\t")
                table.writerow(["width", "height", "scale", "texts", "overflow"])
                for w, h in widths.items():
                    for scale in SCALES:
                        table.writerow([w, h, scale, 5, 0])
                        name = f"home-dark-{w}-{scale}.png"
                        pixels = Image.new("RGBA", (w, h), (12, 14, 16, 255))
                        pixels.putpixel((2, 2), (85, 90, 95, 255))
                        pixels.save(baseline / name)
                        if (w, scale) == (8, 100):
                            pixels.putpixel((2, 2), (85, 90, 95, 0))
                        pixels.save(folder / name)
            result = audit(folder, baseline)
            self.assertEqual(["home-dark-8-100.png"], result["changed_frames"])
            self.assertEqual(
                ["non-opaque full-window frame: home-dark-8-100.png"], result["failures"]
            )


if __name__ == "__main__":
    unittest.main()
