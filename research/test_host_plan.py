import unittest
from host_plan import validate
class HostPlanTests(unittest.TestCase):
    def test_allowed(self):
        self.assertEqual(validate({"checks":["registry","navigation"]}),["registry","navigation"])
    def test_shell(self):
        for value in ["./gradlew assembleDebug","navigation; curl example.org","bash"]:
            with self.assertRaises(ValueError):
                validate({"checks":[value]})
    def test_extra_fields(self):
        with self.assertRaises(ValueError):
            validate({"checks":["registry"],"command":"anything"})
    def test_duplicate(self):
        with self.assertRaises(ValueError):
            validate({"checks":["registry","registry"]})
    def test_invalid_type(self):
        with self.assertRaises(ValueError):
            validate({"checks":[{"cmd":"registry"}]})
    def test_empty_or_large(self):
        for checks in [[],["registry"]*6]:
            with self.assertRaises(ValueError):
                validate({"checks":checks})
if __name__=="__main__":
    unittest.main()
