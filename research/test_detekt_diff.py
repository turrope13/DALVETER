import unittest
import xml.etree.ElementTree as ET
from detekt_diff import compare, index

def report(*rows):
    root = ET.Element("checkstyle")
    for path, rule, count in rows:
        file = ET.SubElement(root, "file", name=path)
        for _ in range(count):
            ET.SubElement(file, "error", source="detekt." + rule)
    return root

A = "app/src/main/java/A.kt"
B = "app/src/main/java/B.kt"

class DiffTests(unittest.TestCase):
    def test_equal(self):
        r = report((A, "MagicNumber", 2))
        self.assertEqual(compare(r, r)["increases"], [])
        self.assertEqual(compare(r, r)["decreases"], [])
    def test_moved_finding_is_visible(self):
        d = compare(report((A, "MagicNumber", 1)), report((B, "MagicNumber", 1)))
        self.assertEqual(d["previous"], d["current"])
        self.assertEqual(d["increases"][0]["path"], B)
        self.assertEqual(d["decreases"][0]["path"], A)
    def test_duplicate_entries_aggregate(self):
        self.assertEqual(index(report((A, "Rule", 1), (A, "Rule", 2)))[(A, "Rule")], 3)
    def test_rules_are_independent(self):
        d = compare(report((A, "RuleA", 2)), report((A, "RuleB", 2)))
        self.assertEqual(d["increases"][0]["rule"], "RuleB")
        self.assertEqual(d["decreases"][0]["rule"], "RuleA")
    def test_invalid_path(self):
        for path in ("/tmp/A.kt", "app/src/../A.kt", "other/A.kt"):
            with self.assertRaises(ValueError):
                index(report((path, "Rule", 1)))
    def test_wrong_root(self):
        with self.assertRaises(ValueError):
            index(ET.Element("wrong"))
