import os
import tempfile
import time
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET

from dalveter_junit_receipt import BASELINE, PROBE, receipt


def write_suite(root, name, cases):
    suite = ET.Element("testsuite", name=name)
    for method, kind in cases:
        row = ET.SubElement(suite, "testcase", classname=name, name=method)
        if kind:
            ET.SubElement(row, kind, message="SYNTHETIC_PRIVATE_SENTINEL").text = "private traceback"
    p = root / f"TEST-{name}.xml"
    p.write_bytes(ET.tostring(suite, encoding="utf-8"))
    return p


class ReceiptTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.start = time.time_ns() - 2_000_000_000
        self.original = [(name, None) for name in BASELINE[1]]
        self.companion = [(name, None) for name in PROBE[1]]

    def test_exact_fresh_pair_pass(self):
        write_suite(self.root, BASELINE[0], self.original)
        result = receipt(self.root, self.start, "baseline", 0)
        self.assertEqual(result["status"], "PASS")
        self.assertEqual(result["totals"]["PASS"], 2)

    def test_probe_success_does_not_mask_original_failure(self):
        write_suite(self.root, BASELINE[0], [(self.original[0][0], "failure"), self.original[1]])
        write_suite(self.root, PROBE[0], self.companion)
        result = receipt(self.root, self.start, "both", 1)
        self.assertEqual(result["status"], "FAIL")
        self.assertEqual(result["totals"], {"PASS": 3, "FAIL": 1, "ERROR": 0, "SKIP": 0})
        self.assertNotIn("SYNTHETIC_PRIVATE_SENTINEL", str(result))

    def test_stale_and_missing_not_counted(self):
        p = write_suite(self.root, BASELINE[0], self.original)
        os.utime(p, ns=(self.start - 1, self.start - 1))
        result = receipt(self.root, self.start, "both", 0)
        self.assertEqual(result["status"], "BLOCKED")
        self.assertEqual([x["state"] for x in result["reports"]], ["STALE", "MISSING"])
        self.assertEqual(result["executed"], 0)

    def test_duplicate_case_rejects_pair(self):
        write_suite(self.root, BASELINE[0], [self.original[0], self.original[0]])
        result = receipt(self.root, self.start, "baseline", 0)
        self.assertEqual(result["reports"][0]["state"], "CASE_SET_MISMATCH")
        self.assertEqual(result["executed"], 0)

    def test_symlink_not_read(self):
        p = write_suite(self.root, BASELINE[0], self.original)
        other = self.root / "other.xml"
        p.rename(other)
        p.symlink_to(other)
        result = receipt(self.root, self.start, "baseline", 0)
        self.assertEqual(result["reports"][0]["state"], "UNREADABLE")

    def test_xml_with_doctype_rejected(self):
        p = self.root / f"TEST-{BASELINE[0]}.xml"
        p.write_text('<!DOCTYPE testsuite><testsuite/>', encoding="utf-8")
        result = receipt(self.root, self.start, "baseline", 0)
        self.assertEqual(result["reports"][0]["state"], "INVALID_XML")

    def test_pass_xml_with_failed_gradle_is_blocked(self):
        write_suite(self.root, BASELINE[0], self.original)
        result = receipt(self.root, self.start, "baseline", 1)
        self.assertEqual(result["status"], "BLOCKED")
        self.assertEqual(result["totals"]["PASS"], 2)

    def test_skip_not_an_execution(self):
        write_suite(self.root, BASELINE[0], [(self.original[0][0], "skipped"), self.original[1]])
        result = receipt(self.root, self.start, "baseline", 0)
        self.assertEqual(result["status"], "INCOMPLETE")
        self.assertEqual(result["totals"]["SKIP"], 1)
        self.assertEqual(result["executed"], 1)
