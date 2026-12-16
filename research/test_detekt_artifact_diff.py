import hashlib
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from detekt_artifact_diff import compare, load_artifact

OLD, NEW = "a" * 40, "b" * 40
OLD_XML = b"""<checkstyle><file name="app/a.kt">
<error source="detekt.MagicNumber" message="literal" line="8"/>
<error source="detekt.ReturnCount" message="returns" line="9"/>
</file></checkstyle>"""
NEW_XML = b"""<checkstyle><file name="app/a.kt">
<error source="detekt.MagicNumber" message="literal" line="80"/>
<error source="detekt.MagicNumber" message="literal" line="81"/>
</file></checkstyle>"""


class ArtifactDiffTest(unittest.TestCase):
    def bundle(self, root, sha, xml, digest=None):
        path = Path(root) / f"{sha}.zip"
        with ZipFile(path, "w") as z:
            z.writestr("commit.txt", sha + "\n")
            z.writestr("checkstyle.xml", xml)
            checksum = digest or hashlib.sha256(xml).hexdigest()
            z.writestr("SHA256SUMS.txt", checksum + "  checkstyle.xml\n")
        return path

    def test_line_moves_do_not_count_as_new_but_same_total_replacements_do(self):
        with tempfile.TemporaryDirectory() as root:
            old = load_artifact(self.bundle(root, OLD, OLD_XML), OLD)
            new = load_artifact(self.bundle(root, NEW, NEW_XML), NEW)
            result = compare(old, new)
        self.assertEqual(result["added_count"], 1)
        self.assertEqual(result["removed_count"], 1)
        self.assertEqual(result["added"][0]["rule"], "MagicNumber")
        self.assertEqual(result["added"][0]["current_lines"], [80, 81])
        self.assertEqual(result["removed"][0]["rule"], "ReturnCount")

    def test_rejects_different_commit(self):
        with tempfile.TemporaryDirectory() as root, self.assertRaisesRegex(ValueError, "commit"):
            load_artifact(self.bundle(root, OLD, OLD_XML), NEW)

    def test_rejects_wrong_digest_and_unexpected_root(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaisesRegex(ValueError, "checksum"):
                load_artifact(self.bundle(root, OLD, OLD_XML, "0" * 64), OLD)
            with self.assertRaisesRegex(ValueError, "Checkstyle"):
                load_artifact(self.bundle(root, NEW, b"<invalid/>"), NEW)


if __name__ == "__main__":
    unittest.main()
