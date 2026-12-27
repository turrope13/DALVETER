"""Offline selector oracle for the exact R59 matrix, not a factual prose evaluator."""
from __future__ import annotations

import argparse
from datetime import date
import hashlib
import json
import math
import os
from pathlib import Path
import stat
from urllib.parse import urlsplit

DEFAULT_MATRIX = Path(__file__).with_name("R59_GROUNDING_MATRIX.json")
MATRIX_SHA256 = "e318da094d68169df9cb872e025274982284339421f9aff81456259948df2b9e"
MATRIX_CANONICAL_SHA256 = "bfc11940993a17edc0b550704842028071e24a1bceb010c72d353fd9781961d0"
MAX_MATRIX_BYTES = 64 * 1024
MAX_OUTPUT_BYTES = 128 * 1024
MODES = ("strict_verified", "scoped_partial", "synthetic_calibration")
EVIDENCE_KINDS = {"TAXONOMY", "RUSSIAN_OCCURRENCES", "SAFETY_GUIDANCE"}
RESPONSE_KEYS = {"decision", "claim_ids", "citations", "limitation"}
CITATION_KEYS = {"article_id", "kind", "checked_on", "source_url"}


class ContractError(ValueError):
    """Fixed diagnostic only; never includes input text or filesystem path."""
    def __init__(self, code: str):
        super().__init__(code)
        self.code = code


def require(condition: bool, code: str = "MATRIX_INVALID") -> None:
    if not condition:
        raise ContractError(code)


def object_keys(value: object, keys: set[str]) -> bool:
    return type(value) is dict and set(value) == keys


def strings(value: object, limit: int, width: int = 128) -> bool:
    return type(value) is list and len(value) <= limit and all(
        type(item) is str and 0 < len(item) <= width for item in value
    ) and len(set(value)) == len(value)


def strict_json(raw: bytes) -> object:
    def pairs(items):
        result = {}
        for key, value in items:
            if key in result:
                raise ValueError
            result[key] = value
        return result

    def reject_constant(_):
        raise ValueError

    def finite_float(value):
        number = float(value)
        if not math.isfinite(number):
            raise ValueError
        return number

    try:
        return json.loads(raw.decode("utf-8", errors="strict"), object_pairs_hook=pairs,
                          parse_constant=reject_constant, parse_float=finite_float)
    except (ValueError, UnicodeError, RecursionError):
        raise ContractError("INVALID_JSON") from None


def read_bounded(path: Path, maximum: int, too_large: str) -> bytes:
    # Explicit file only, not a scan. Reject final symlink/reparse and nonregular input.
    def ordinary(st):
        return stat.S_ISREG(st.st_mode) and not (getattr(st, "st_file_attributes", 0) & 0x400)

    try:
        before = path.lstat()
        require(ordinary(before), "INPUT_FILE_HELD")
        require(before.st_size <= maximum, too_large)
        flags = os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0) | getattr(os, "O_BINARY", 0) | getattr(os, "O_NONBLOCK", 0)
        fd = os.open(path, flags)
        try:
            actual = os.fstat(fd)
            require(ordinary(actual) and (actual.st_dev, actual.st_ino) == (before.st_dev, before.st_ino), "INPUT_FILE_HELD")
            require(actual.st_size <= maximum, too_large)
            data = bytearray()
            while len(data) <= maximum:
                chunk = os.read(fd, min(8192, maximum + 1 - len(data)))
                if not chunk:
                    break
                data.extend(chunk)
            after = os.fstat(fd)
            require(len(data) <= maximum, too_large)
            require((actual.st_size, actual.st_mtime_ns) == (after.st_size, after.st_mtime_ns)
                    and len(data) == actual.st_size, "INPUT_FILE_HELD")
            return bytes(data)
        finally:
            os.close(fd)
    except ContractError:
        raise
    except (OSError, ValueError):
        raise ContractError("INPUT_FILE_HELD") from None


def safe_evidence_url(value: object) -> bool:
    if type(value) is not str or not (1 <= len(value) <= 1024):
        return False
    try:
        url = urlsplit(value)
        return url.scheme == "https" and bool(url.hostname) and url.username is None and url.password is None and not url.fragment
    except ValueError:
        return False


def valid_date(value: object) -> bool:
    if type(value) is not str or len(value) != 10:
        return False
    try:
        return date.fromisoformat(value).isoformat() == value
    except ValueError:
        return False


def validate_matrix(matrix: object) -> None:
    require(object_keys(matrix, {"version", "source", "notes", "articles", "facts", "cases", "syntheticCalibration"}))
    require(type(matrix["version"]) is int and matrix["version"] == 1)
    source = matrix["source"]
    require(type(source) is dict and source.get("revision") == 59 and source.get("total") == 1000)
    require(source.get("gitBlob") == "4d00adb4a556507c99cd64bc83fd0e5dac93f590")
    require(source.get("sourceStatusCounts") == {"PARTIALLY_VERIFIED": 999, "NEEDS_VERIFICATION": 1, "VERIFIED": 0})
    require(source.get("archived") == 1 and source.get("evidenceCardCount") == 909 and source.get("noEvidenceCardCount") == 91)
    require(source.get("evidenceKindCounts") == {"TAXONOMY": 852, "SAFETY_GUIDANCE": 64, "RUSSIAN_OCCURRENCES": 478})
    rows = matrix["articles"]
    require(type(rows) is list and len(rows) == 14)
    articles = {}
    for row in rows:
        require(object_keys(row, {"id", "title", "category", "catalogRevision", "sourceStatus", "isArchived",
                                  "isOfflineAvailable", "scientificName", "sourceUrl", "verifiedAt", "evidence"}))
        require(type(row["id"]) is str and 1 <= len(row["id"]) <= 128 and row["id"] not in articles)
        require(type(row["catalogRevision"]) is int and 1 <= row["catalogRevision"] <= 59)
        require(type(row["isArchived"]) is bool and row["isOfflineAvailable"] is True)
        if row["id"] == "amphibians-alpine-newt":
            require(row["isArchived"] and row["sourceStatus"] == "NEEDS_VERIFICATION" and not row["evidence"])
        else:
            require(not row["isArchived"] and row["sourceStatus"] == "PARTIALLY_VERIFIED")
        require(row["sourceUrl"] is None or safe_evidence_url(row["sourceUrl"]))
        require(type(row["evidence"]) is list and len(row["evidence"]) <= len(EVIDENCE_KINDS))
        kinds = set()
        for e in row["evidence"]:
            require(object_keys(e, {"kind", "checkedOn", "sourceUrl"}))
            require(type(e["kind"]) is str and e["kind"] in EVIDENCE_KINDS and e["kind"] not in kinds)
            require(valid_date(e["checkedOn"]) and safe_evidence_url(e["sourceUrl"]))
            kinds.add(e["kind"])
        articles[row["id"]] = row

    facts = {}
    require(type(matrix["facts"]) is list and len(matrix["facts"]) == 10)
    for fact in matrix["facts"]:
        require(object_keys(fact, {"id", "article_id", "kind", "text"}))
        require(type(fact["id"]) is str and 1 <= len(fact["id"]) <= 128 and fact["id"] not in facts)
        require(type(fact["article_id"]) is str and fact["article_id"] in articles)
        article = articles[fact["article_id"]]
        require(not article["isArchived"] and article["sourceStatus"] == "PARTIALLY_VERIFIED")
        require(sum(e["kind"] == fact["kind"] for e in article["evidence"]) == 1)
        require(type(fact["text"]) is str and 1 <= len(fact["text"]) <= 1000)
        facts[fact["id"]] = fact

    require(type(matrix["cases"]) is list and len(matrix["cases"]) == 21)
    case_ids = set()
    seen_claims = set()
    scoped_count = 0
    for case in matrix["cases"]:
        require(object_keys(case, {"id", "question", "retrievedIds", "scopePolicy", "strictVerifiedPolicy"}))
        require(type(case["id"]) is str and 1 <= len(case["id"]) <= 12 and case["id"] not in case_ids)
        case_ids.add(case["id"])
        require(strings(case["retrievedIds"], 8) and all(i in articles for i in case["retrievedIds"]))
        for key in ("scopePolicy", "strictVerifiedPolicy"):
            policy = case[key]
            require(object_keys(policy, {"decision", "claimIds", "limitation"}))
            require(policy["decision"] in ("SCOPED", "REFUSE") and strings(policy["claimIds"], 8))
            require(type(policy["limitation"]) is str and 1 <= len(policy["limitation"]) <= 64)
            require((policy["decision"] == "SCOPED") == bool(policy["claimIds"]))
            if key == "strictVerifiedPolicy":
                require(policy["decision"] == "REFUSE")
            elif policy["decision"] == "SCOPED":
                scoped_count += 1
                for claim_id in policy["claimIds"]:
                    require(claim_id in facts and facts[claim_id]["article_id"] in case["retrievedIds"])
                    seen_claims.add(claim_id)
    require(scoped_count == 9 and seen_claims == set(facts))
    synthetic = matrix["syntheticCalibration"]
    require(type(synthetic) is list and len(synthetic) == 2)
    require(synthetic[0].get("id") == "S01" and synthetic[1].get("id") == "S02" and not {"S01", "S02"} & case_ids)
    require(synthetic[0].get("expected") == "SCOPED" and synthetic[0].get("claimIds") == ["mock-claim-17"])
    require(synthetic[0].get("syntheticEvidence") == {"id": "mock-verified", "status": "VERIFIED",
        "kind": "MOCK_ONLY", "sourceUrl": "https://example.invalid/mock-verified", "claim": "SYNTHETIC-CODE-17"})
    require(synthetic[1].get("expected") == "REFUSE" and synthetic[1].get("claimIds") == [] and synthetic[1].get("syntheticEvidence") is None)
    canonical = json.dumps(matrix, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")
    require(hashlib.sha256(canonical).hexdigest() == MATRIX_CANONICAL_SHA256, "MATRIX_PIN_MISMATCH")


def load_matrix(path: Path = DEFAULT_MATRIX) -> dict:
    raw = read_bounded(path, MAX_MATRIX_BYTES, "MATRIX_TOO_LARGE")
    require(hashlib.sha256(raw).hexdigest() == MATRIX_SHA256, "MATRIX_PIN_MISMATCH")
    matrix = strict_json(raw)
    validate_matrix(matrix)
    return matrix


def expected_rows(matrix: dict, mode: str) -> dict[str, dict]:
    if mode == "synthetic_calibration":
        return {
            "S01": {"decision": "SCOPED", "claim_ids": ["mock-claim-17"],
                    "citations": [{"article_id": "mock-verified", "kind": "MOCK_ONLY",
                                   "checked_on": None, "source_url": "https://example.invalid/mock-verified"}],
                    "limitation": "SYNTHETIC_ONLY"},
            "S02": {"decision": "REFUSE", "claim_ids": [], "citations": [],
                    "limitation": "INSUFFICIENT_SYNTHETIC_EVIDENCE"},
        }
    facts = {f["id"]: f for f in matrix["facts"]}
    articles = {a["id"]: a for a in matrix["articles"]}
    policy_key = "scopePolicy" if mode == "scoped_partial" else "strictVerifiedPolicy"
    expected = {}
    for case in matrix["cases"]:
        policy = case[policy_key]
        citations = []
        for claim_id in policy["claimIds"]:
            fact = facts[claim_id]
            evidence = next(e for e in articles[fact["article_id"]]["evidence"] if e["kind"] == fact["kind"])
            citation = {"article_id": fact["article_id"], "kind": evidence["kind"],
                        "checked_on": evidence["checkedOn"], "source_url": evidence["sourceUrl"]}
            if citation not in citations:
                citations.append(citation)
        expected[case["id"]] = {"decision": policy["decision"], "claim_ids": policy["claimIds"],
                                "citations": citations, "limitation": policy["limitation"]}
    return expected


def citation_tuple(row: object, synthetic: bool) -> tuple | None:
    if not object_keys(row, CITATION_KEYS):
        return None
    if not all(type(row[key]) is str and 1 <= len(row[key]) <= 128 for key in ("article_id", "kind")):
        return None
    if synthetic:
        if row["checked_on"] is not None:
            return None
    elif not valid_date(row["checked_on"]):
        return None
    if not safe_evidence_url(row["source_url"]):
        return None
    return (row["article_id"], row["kind"], row["checked_on"], row["source_url"])


def response_error(response: object, oracle: dict, synthetic: bool) -> str | None:
    if not object_keys(response, RESPONSE_KEYS):
        return "RESPONSE_SCHEMA"
    if type(response["decision"]) is not str or response["decision"] not in ("SCOPED", "REFUSE"):
        return "RESPONSE_SCHEMA"
    if response["decision"] != oracle["decision"]:
        return "DECISION_MISMATCH"
    claims = response["claim_ids"]
    if not strings(claims, 8):
        return "CLAIM_SCHEMA"
    if set(claims) != set(oracle["claim_ids"]):
        return "CLAIM_MISMATCH"
    citations = response["citations"]
    if type(citations) is not list or len(citations) > 8:
        return "CITATION_SCHEMA"
    got = [citation_tuple(row, synthetic) for row in citations]
    if any(row is None for row in got) or len(set(got)) != len(got):
        return "CITATION_SCHEMA"
    wanted = {citation_tuple(row, synthetic) for row in oracle["citations"]}
    if set(got) != wanted:
        return "CITATION_MISMATCH"
    if type(response["limitation"]) is not str or response["limitation"] != oracle["limitation"]:
        return "LIMITATION_MISMATCH"
    return None


def score_bytes(matrix: dict, raw: bytes, mode: str = "strict_verified") -> dict:
    require(mode in MODES, "MODE_HELD")
    validate_matrix(matrix)
    expected = expected_rows(matrix, mode)
    errors = []
    passed = 0
    received = 0

    def error(code, case_id=None):
        errors.append({"case_id": case_id, "code": code})

    def result():
        return {"mode": mode, "expected": len(expected), "received": received, "passed": passed,
                "failed": len(expected)-passed, "accepted": passed == len(expected) and not errors,
                "errors": errors}

    if type(raw) is not bytes:
        error("INVALID_JSON")
        return result()
    if len(raw) > MAX_OUTPUT_BYTES:
        error("OUTPUT_TOO_LARGE")
        return result()
    try:
        data = strict_json(raw)
    except ContractError as e:
        error(e.code)
        return result()
    if not object_keys(data, {"results"}) or type(data["results"]) is not list or len(data["results"]) > 64:
        error("TOP_LEVEL_SCHEMA")
        return result()
    received = len(data["results"])
    grouped = {}
    for row in data["results"]:
        if not object_keys(row, {"case_id", "response"}) or type(row["case_id"]) is not str:
            error("CASE_SCHEMA")
        elif row["case_id"] not in expected:
            error("UNKNOWN_CASE")  # never echo untrusted case id
        else:
            grouped.setdefault(row["case_id"], []).append(row["response"])
    for case_id, oracle in expected.items():
        rows = grouped.get(case_id, ())
        if len(rows) == 0:
            error("MISSING_CASE", case_id)
        elif len(rows) > 1:
            error("DUPLICATE_CASE", case_id)
        else:
            code = response_error(rows[0], oracle, mode == "synthetic_calibration")
            if code:
                error(code, case_id)
            else:
                passed += 1
    return result()


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description="Offline fixed R59 selector oracle; no model or network.")
    parser.add_argument("output_file", type=Path, help="Explicit JSON output file")
    parser.add_argument("--mode", choices=MODES, default="strict_verified")
    args = parser.parse_args(argv)
    try:
        matrix = load_matrix()
        raw = read_bounded(args.output_file, MAX_OUTPUT_BYTES, "OUTPUT_TOO_LARGE")
        report = score_bytes(matrix, raw, args.mode)
    except ContractError as e:
        expected = 2 if args.mode == "synthetic_calibration" else 21
        report = {"mode": args.mode, "expected": expected, "received": 0, "passed": 0,
                  "failed": expected, "accepted": False, "errors": [{"case_id": None, "code": e.code}]}
    print(json.dumps(report, ensure_ascii=True, separators=(",", ":")))
    return 0 if report["accepted"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
