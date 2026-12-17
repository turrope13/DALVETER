import csv
from pathlib import Path
import tempfile
import unittest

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


if __name__ == "__main__":
    unittest.main()
