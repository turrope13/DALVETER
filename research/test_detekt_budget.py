import unittest
from detekt_budget import assess, locations_for_increases
import xml.etree.ElementTree as ET
class BudgetTests(unittest.TestCase):
    def test_equal(self):
        self.assertFalse(assess({"by_rule":{"a":3}},{"by_rule":{"a":3}})["increases"])
    def test_new_rule(self):
        self.assertIn("new",assess({"by_rule":{"new":1}},{"by_rule":{}})["increases"])
    def test_increase_despite_lower_total(self):
        r=assess({"by_rule":{"a":2}},{"by_rule":{"a":1,"b":5}})
        self.assertIn("a",r["increases"])
        self.assertIn("b",r["decreases"])
    def test_removal(self):
        self.assertFalse(assess({"by_rule":{}},{"by_rule":{"a":4}})["increases"])
    def test_locations_rank_files_and_preserve_counts(self):
        root = ET.fromstring(
            '<checkstyle><file name="b.kt"><error source="detekt.Rule" line="3"/>'
            '<error source="detekt.Rule" line="1"/></file>'
            '<file name="a.kt"><error source="detekt.Rule" line="9"/>'
            '<error source="detekt.Other" line="2"/></file></checkstyle>'
        )
        result = locations_for_increases(root, {"Rule": {}}, 1)
        self.assertEqual(result["Rule"]["files"], 2)
        self.assertEqual(result["Rule"]["samples"], [
            {"path": "b.kt", "line": 1, "findings": 2}
        ])
        self.assertNotIn("Other", result)

    def test_locations_ties_and_missing_line_are_deterministic(self):
        root = ET.fromstring(
            '<checkstyle><file name="b"><error source="Rule" line="x"/></file>'
            '<file name="a"><error source="Rule"/></file></checkstyle>'
        )
        self.assertEqual(locations_for_increases(root, {"Rule": {}})["Rule"]["samples"], [
            {"path": "a", "line": 0, "findings": 1},
            {"path": "b", "line": 0, "findings": 1},
        ])

    def test_locations_reject_invalid_bounds(self):
        root = ET.fromstring("<checkstyle/>")
        for limit in (0, 26):
            with self.assertRaises(ValueError):
                locations_for_increases(root, {}, limit)

if __name__=="__main__":
    unittest.main()
