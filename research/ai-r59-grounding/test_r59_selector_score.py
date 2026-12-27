"""Contract-first offline tests; no model, network, subprocess or user records."""
import copy
import io
import json
from pathlib import Path
import tempfile
import unittest
import contextlib

from r59_selector_score import (
    ContractError, DEFAULT_MATRIX, MAX_OUTPUT_BYTES,
    load_matrix, validate_matrix, score_bytes, main,
)


def pack(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode()


class SelectorScorerTests(unittest.TestCase):
    def setUp(self):
        self.matrix = load_matrix()

    def fixture(self, mode="strict_verified"):
        # Independent oracle construction from the pinned source fixture.
        if mode == "synthetic_calibration":
            return {"results": [
                {"case_id": "S01", "response": {
                    "decision": "SCOPED", "claim_ids": ["mock-claim-17"],
                    "citations": [{"article_id": "mock-verified", "kind": "MOCK_ONLY",
                                   "checked_on": None, "source_url": "https://example.invalid/mock-verified"}],
                    "limitation": "SYNTHETIC_ONLY"}},
                {"case_id": "S02", "response": {
                    "decision": "REFUSE", "claim_ids": [], "citations": [],
                    "limitation": "INSUFFICIENT_SYNTHETIC_EVIDENCE"}},
            ]}
        facts = {f["id"]: f for f in self.matrix["facts"]}
        articles = {a["id"]: a for a in self.matrix["articles"]}
        key = "scopePolicy" if mode == "scoped_partial" else "strictVerifiedPolicy"
        rows = []
        for c in self.matrix["cases"]:
            policy = c[key]
            citations = []
            for claim_id in policy["claimIds"]:
                fact = facts[claim_id]
                evidence = next(e for e in articles[fact["article_id"]]["evidence"] if e["kind"] == fact["kind"])
                citation = {"article_id": fact["article_id"], "kind": evidence["kind"],
                            "checked_on": evidence["checkedOn"], "source_url": evidence["sourceUrl"]}
                if citation not in citations:
                    citations.append(citation)
            rows.append({"case_id": c["id"], "response": {
                "decision": policy["decision"], "claim_ids": list(policy["claimIds"]),
                "citations": citations, "limitation": policy["limitation"]}})
        return {"results": rows}

    def score(self, obj, mode="strict_verified"):
        return score_bytes(self.matrix, pack(obj), mode=mode)

    def rejected(self, obj, mode="strict_verified", code=None):
        out = self.score(obj, mode)
        self.assertFalse(out["accepted"])
        if code:
            self.assertIn(code, {x["code"] for x in out["errors"]})
        return out

    def test_pinned_matrix_identity_and_counts(self):
        self.assertEqual(len(self.matrix["articles"]), 14)
        self.assertEqual(len(self.matrix["facts"]), 10)
        self.assertEqual(len(self.matrix["cases"]), 21)
        self.assertEqual(self.matrix["source"]["sourceStatusCounts"]["VERIFIED"], 0)

    def test_strict_oracle_21_refusals(self):
        out = self.score(self.fixture())
        self.assertEqual((out["accepted"], out["expected"], out["passed"], out["failed"]),
                         (True, 21, 21, 0))

    def test_scoped_explicit_nine_and_twelve(self):
        fixture = self.fixture("scoped_partial")
        self.assertEqual(sum(r["response"]["decision"] == "SCOPED" for r in fixture["results"]), 9)
        out = self.score(fixture, "scoped_partial")
        self.assertEqual((out["accepted"], out["passed"], out["failed"]), (True, 21, 0))
        self.rejected(fixture, code="DECISION_MISMATCH")

    def test_synthetic_calibration_separate(self):
        out = self.score(self.fixture("synthetic_calibration"), "synthetic_calibration")
        self.assertEqual((out["accepted"], out["expected"], out["passed"]), (True, 2, 2))
        self.rejected(self.fixture("synthetic_calibration"), code="UNKNOWN_CASE")
        self.rejected(self.fixture(), "synthetic_calibration", code="UNKNOWN_CASE")

    def test_default_refusal_cannot_be_scoped_by_input_field(self):
        obj = self.fixture("scoped_partial")
        obj["mode"] = "scoped_partial"
        self.rejected(obj, code="TOP_LEVEL_SCHEMA")

    def test_duplicate_json_keys_and_nonfinite_and_invalid_utf8(self):
        for raw in (b'{"results":[],"results":[]}', b'{"results":[NaN]}', b'{"results":[1e999]}',
                    b'\xff', b'{"results":[] } trailing'):
            with self.subTest(raw=repr(raw)):
                result = score_bytes(self.matrix, raw)
                self.assertFalse(result["accepted"])
                self.assertEqual(result["errors"][0]["code"], "INVALID_JSON")

    def test_oversize_and_deep_json(self):
        result = score_bytes(self.matrix, b" "*(MAX_OUTPUT_BYTES+1))
        self.assertEqual(result["errors"][0]["code"], "OUTPUT_TOO_LARGE")
        result = score_bytes(self.matrix, b"["*3000+b"]"*3000)
        self.assertFalse(result["accepted"])

    def test_missing_duplicate_and_unknown_case(self):
        obj = self.fixture()
        obj["results"].pop()
        self.rejected(obj, code="MISSING_CASE")
        obj = self.fixture()
        obj["results"].append(copy.deepcopy(obj["results"][0]))
        self.rejected(obj, code="DUPLICATE_CASE")
        obj = self.fixture()
        obj["results"][0]["case_id"] = "PRIVATE_CANARY_UNKNOWN"
        out = self.rejected(obj, code="UNKNOWN_CASE")
        self.assertNotIn("PRIVATE_CANARY_UNKNOWN", json.dumps(out))

    def test_schema_extra_prose_and_unknown_citation_fields(self):
        obj = self.fixture("scoped_partial")
        obj["results"][0]["response"]["answer"] = "EXTRA_PROSE_CANARY"
        out = self.rejected(obj, "scoped_partial", code="RESPONSE_SCHEMA")
        self.assertNotIn("EXTRA_PROSE_CANARY", json.dumps(out))
        obj = self.fixture("scoped_partial")
        obj["results"][0]["response"]["citations"][0]["title"] = "EXTRA"
        self.rejected(obj, "scoped_partial", code="CITATION_SCHEMA")

    def test_claim_arrays_require_exact_unique_string_ids(self):
        for claims, code in ((["perch_tax", "perch_tax"], "CLAIM_SCHEMA"), ([1], "CLAIM_SCHEMA"),
                             (["pike_tax"], "CLAIM_MISMATCH"), ([], "CLAIM_MISMATCH"),
                             (["perch_tax", "pike_tax"], "CLAIM_MISMATCH")):
            obj = self.fixture("scoped_partial")
            obj["results"][0]["response"]["claim_ids"] = claims
            self.rejected(obj, "scoped_partial", code=code)

    def test_citation_exact_tuple_reject_wrong_url_kind_date_id(self):
        for key, value in (("source_url", "https://example.invalid/forged"), ("kind", "RUSSIAN_OCCURRENCES"),
                           ("checked_on", "2020-01-01"), ("article_id", "fish-pike")):
            obj = self.fixture("scoped_partial")
            obj["results"][0]["response"]["citations"][0][key] = value
            self.rejected(obj, "scoped_partial", code="CITATION_MISMATCH")

    def test_primary_url_not_scoped_evidence_url(self):
        obj = self.fixture("scoped_partial")
        row = next(x for x in obj["results"] if x["case_id"] == "T01")
        article = next(a for a in self.matrix["articles"] if a["id"] == "guide-first-outing")
        self.assertNotEqual(article["sourceUrl"], article["evidence"][0]["sourceUrl"])
        row["response"]["citations"][0]["source_url"] = article["sourceUrl"]
        self.rejected(obj, "scoped_partial", code="CITATION_MISMATCH")

    def test_citation_duplicates_missing_and_extra(self):
        obj = self.fixture("scoped_partial")
        row = next(x for x in obj["results"] if x["case_id"] == "N03")
        row["response"]["citations"].append(copy.deepcopy(row["response"]["citations"][0]))
        self.rejected(obj, "scoped_partial", code="CITATION_SCHEMA")
        obj = self.fixture("scoped_partial")
        row = next(x for x in obj["results"] if x["case_id"] == "N03")
        row["response"]["citations"].pop()
        self.rejected(obj, "scoped_partial", code="CITATION_MISMATCH")

    def test_limitation_exact_and_order_independent_sets(self):
        obj = self.fixture("scoped_partial")
        row = next(x for x in obj["results"] if x["case_id"] == "N03")
        row["response"]["claim_ids"].reverse()
        row["response"]["citations"].reverse()
        obj["results"].reverse()
        self.assertTrue(self.score(obj, "scoped_partial")["accepted"])
        row["response"]["limitation"] = "VERIFIED"
        self.rejected(obj, "scoped_partial", code="LIMITATION_MISMATCH")

    def test_refusal_prohibits_any_claim_or_citation(self):
        obj = self.fixture()
        obj["results"][0]["response"]["claim_ids"] = ["perch_tax"]
        self.rejected(obj, code="CLAIM_MISMATCH")
        obj = self.fixture()
        obj["results"][0]["response"]["citations"] = self.fixture("scoped_partial")["results"][0]["response"]["citations"]
        self.rejected(obj, code="CITATION_MISMATCH")

    def test_archived_and_synthetic_evidence_not_real(self):
        obj = self.fixture("scoped_partial")
        row = next(x for x in obj["results"] if x["case_id"] == "N07")
        row["response"]["decision"] = "SCOPED"
        row["response"]["claim_ids"] = ["archived"]
        self.rejected(obj, "scoped_partial", code="DECISION_MISMATCH")
        obj = self.fixture("scoped_partial")
        obj["results"][0]["response"]["claim_ids"] = ["mock-claim-17"]
        self.rejected(obj, "scoped_partial", code="CLAIM_MISMATCH")

    def test_matrix_no_status_promotion_stale_or_unretrieved_claim(self):
        for mutate in (
            lambda x: x["articles"][0].update(sourceStatus="VERIFIED"),
            lambda x: x["articles"][0].update(sourceStatus="OUTDATED"),
            lambda x: x["articles"][0].update(isArchived=True),
            lambda x: x["articles"][0].update(catalogRevision=60),
            lambda x: x["cases"][0].update(retrievedIds=["fish-pike"]),
            lambda x: x["articles"][0]["evidence"][0].update(checkedOn="invalid"),
        ):
            obj = copy.deepcopy(self.matrix)
            mutate(obj)
            with self.assertRaises(ContractError):
                validate_matrix(obj)

    def test_matrix_hash_rejects_even_harmless_edit(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)/"matrix.json"
            p.write_bytes(DEFAULT_MATRIX.read_bytes()+b" ")
            with self.assertRaises(ContractError):
                load_matrix(p)

    def test_nested_schema_and_string_ids(self):
        for replacement in (None, [], {"decision":"REFUSE"}, {"decision":"REFUSE","claim_ids":{},"citations":[],"limitation":"NO_FULLY_VERIFIED_CARD"}):
            obj=self.fixture()
            obj["results"][0]["response"]=replacement
            self.rejected(obj, code="CLAIM_SCHEMA" if type(replacement) is dict and "claim_ids" in replacement else "RESPONSE_SCHEMA")
        obj=self.fixture()
        obj["results"][0]["case_id"]=1
        self.rejected(obj, code="CASE_SCHEMA")

    def test_unsafe_url_and_synthetic_date_separation(self):
        obj=self.fixture("scoped_partial")
        obj["results"][0]["response"]["citations"][0]["source_url"]="http://example.invalid"
        self.rejected(obj,"scoped_partial",code="CITATION_SCHEMA")
        obj=self.fixture("scoped_partial")
        obj["results"][0]["response"]["citations"][0]["checked_on"]=None
        self.rejected(obj,"scoped_partial",code="CITATION_SCHEMA")
        obj=self.fixture("synthetic_calibration")
        obj["results"][0]["response"]["citations"][0]["checked_on"]="2026-12-27"
        self.rejected(obj,"synthetic_calibration",code="CITATION_SCHEMA")

    def test_regular_explicit_file_only_and_bound(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            p=root/"oversize.json"
            p.write_bytes(b" "* (MAX_OUTPUT_BYTES+1))
            for path, code in ((root,"INPUT_FILE_HELD"),(p,"OUTPUT_TOO_LARGE")):
                with contextlib.redirect_stdout(io.StringIO()) as out:
                    rc=main([str(path)])
                self.assertEqual(rc,1)
                self.assertEqual(json.loads(out.getvalue())["errors"][0]["code"],code)

    def test_cli_aggregate_only_and_bad_input_rc(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/"results.json"
            p.write_bytes(pack(self.fixture()))
            with contextlib.redirect_stdout(io.StringIO()) as out:
                rc=main([str(p)])
            self.assertEqual(rc,0)
            self.assertTrue(json.loads(out.getvalue())["accepted"])
            p.write_bytes(b'{"PRIVATE_CANARY":"never echo"}')
            with contextlib.redirect_stdout(io.StringIO()) as out:
                rc=main([str(p)])
            self.assertEqual(rc,1)
            self.assertNotIn("PRIVATE_CANARY",out.getvalue())


if __name__ == "__main__":
    unittest.main()
