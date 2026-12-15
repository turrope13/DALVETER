import unittest
import xml.etree.ElementTree as ET
from detekt_triage import summarize, classify

class TriageTest(unittest.TestCase):
    def test_counts_and_priority(self):
        root = ET.fromstring('<checkstyle><file name="a.kt"><error source="detekt.MaxLineLength" line="1"/><error source="detekt.SwallowedException" line="2"/><error source="detekt.ThrowingExceptionFromFinally" line="3"/></file><file name="b.kt"><error source="detekt.LongMethod" line="2"/></file></checkstyle>')
        result = summarize(root)
        self.assertEqual(result["total"], 4)
        self.assertEqual(result["by_priority"], {"P1_exception_review": 2, "P2_complexity_review": 1, "P3_style_or_constants": 1})
        self.assertEqual(result["exception_hotspots"], {"a.kt": 2})
        self.assertEqual(result["exception_locations"][0]["line"], "3")
    def test_limit_does_not_drop_counts(self):
        root = ET.fromstring('<checkstyle><file name="x"><error source="detekt.SwallowedException"/><error source="detekt.SwallowedException"/></file></checkstyle>')
        result = summarize(root, 1)
        self.assertEqual(result["total"], 2)
        self.assertEqual(len(result["exception_locations"]), 1)
    def test_empty_report(self):
        self.assertEqual(summarize(ET.fromstring("<checkstyle/>"))["total"], 0)
    def test_invalid_root(self):
        with self.assertRaises(ValueError):
            summarize(ET.fromstring("<unknown/>"))
    def test_unknown_rule_requires_review(self):
        self.assertEqual(classify("UnknownRule"), "P2_other_review")

if __name__ == "__main__":
    unittest.main()
