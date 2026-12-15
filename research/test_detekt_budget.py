import unittest
from detekt_budget import assess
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
if __name__=="__main__":
    unittest.main()
