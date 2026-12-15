import unittest
import importlib.util
from workflow_policy import inspect, parse_workflow
def fixture():
    return {"permissions":{"contents":"read"},"on":{"push":{}},
            "jobs":{"test":{"runs-on":"ubuntu-24.04","steps":[{"uses":"actions/checkout@"+"a"*40,"with":{"persist-credentials":"false"}},{"run":"python3 scripts/lab/run.py"}]}}}
class PolicyTests(unittest.TestCase):
    def test_good(self):
        self.assertEqual(inspect(fixture()),[])
    def test_write(self):
        d=fixture();d["permissions"]["contents"]="write";self.assertTrue(inspect(d))
    def test_unpinned(self):
        d=fixture();d["jobs"]["test"]["steps"][0]["uses"]="actions/checkout@v4";self.assertTrue(inspect(d))
    def test_credentials(self):
        d=fixture();d["jobs"]["test"]["steps"][0]["with"]={};self.assertTrue(inspect(d))
    def test_packaging(self):
        d=fixture();d["jobs"]["test"]["steps"][1]["run"]="echo test\n./gradlew assembleDebug";self.assertTrue(inspect(d))
    def test_target_event(self):
        d=fixture();d["on"]["pull_request_target"]={};self.assertTrue(inspect(d))
    def test_runner(self):
        d=fixture();d["jobs"]["test"]["runs-on"]="self-hosted";self.assertTrue(inspect(d))
@unittest.skipUnless(importlib.util.find_spec("yaml"), "PyYAML is installed in workflow-review")
class WorkflowParserTests(unittest.TestCase):
    def test_on_and_false_remain_strings(self):
        doc = parse_workflow("on: push\npermissions:\n  contents: read\njobs: {}\n")
        self.assertEqual(doc["on"], "push")
        self.assertEqual(parse_workflow("x: false")["x"], "false")
    def test_duplicate_keys_rejected(self):
        for text in ("on: push\non: pull_request_target", "jobs: {a: {runs-on: ubuntu-latest, runs-on: self-hosted}}"):
            with self.assertRaises(ValueError):
                parse_workflow(text)
    def test_custom_tags_and_aliases_rejected(self):
        for text in ("x: !unknown value", "x: &a [*a]", "x: &a value\ny: *a", "x: {<<: {a: b}}"):
            with self.assertRaises(ValueError):
                parse_workflow(text)

if __name__=="__main__":
    unittest.main()
