import json
import unittest

from check_agent_queue import QueueError, decode, validate


def packet(i="gear-1", path="app/src/main/java/gear", **overrides):
    return {
        "id": i,
        "state": "active",
        "assignee": "dot",
        "mode": "app-write",
        "quota": "not-applicable",
        "base_sha": "1" * 40,
        "read_paths": [],
        "write_paths": [path],
        "target_branch": "development/" + i,
        "evidence": None,
    } | overrides


def review(**overrides):
    return packet(
        "review-1", state="queued", assignee="gemini", mode="review-only",
        quota="unknown", read_paths=["app/src/main/java/gear"], write_paths=[],
        target_branch=None,
    ) | overrides


def queue(*packets):
    return {"version": 1, "budget_rub": 0, "provider_fallback": False, "tasks": list(packets)}


def receipt(**overrides):
    return {"commit_sha": "2" * 40, "pr_number": 42, "ci_run_id": 51, "ci_attempt": 1} | overrides


class QueueTests(unittest.TestCase):
    def test_inert_mix_and_adjacent_names_are_admitted(self):
        self.assertEqual(validate(queue(packet(), review(), packet("gear-2", "app/src/main/java/gears"))), 3)

    def test_ids_are_unique_even_for_nonactive_packets(self):
        with self.assertRaisesRegex(QueueError, "duplicate task ID"):
            validate(queue(packet(), packet(state="queued")))

    def test_same_file_or_parent_and_child_are_exclusive_for_active_writes(self):
        for p in ["app/src/main/java/gear", "app/src/main/java/gear/Tool.kt", "app/src/main/java/GeAR/Tool.kt"]:
            with self.subTest(path=p), self.assertRaisesRegex(QueueError, "overlapping active app-write"):
                validate(queue(packet(), packet("gear-2", p)))

    def test_queued_or_done_claims_can_overlap_active_work(self):
        self.assertEqual(validate(queue(packet(), packet("gear-2", state="queued"),
                                        packet("gear-3", state="done"))), 3)

    def test_promotion_ready_continues_holding_a_claim(self):
        with self.assertRaisesRegex(QueueError, "overlapping active app-write"):
            validate(queue(packet(), packet("gear-2", state="promotion-ready", evidence=receipt())))

    def test_externals_cannot_receive_app_writes_or_review_promotion(self):
        for bad in [packet(assignee="gemini"), review(write_paths=["app/src"]),
                    review(state="promotion-ready", quota="free-confirmed", evidence=receipt())]:
            with self.subTest(bad=bad), self.assertRaises(QueueError):
                validate(queue(bad))

    def test_manual_external_review_requires_confirmation_before_active(self):
        with self.assertRaisesRegex(QueueError, "free quota"):
            validate(queue(review(state="active")))
        self.assertEqual(validate(queue(review(state="active", quota="free-confirmed"))), 1)

    def test_main_or_other_unapproved_refs_never_targeted(self):
        for branch in ["main", "refs/heads/main", "release/store", "development/../main", "development/x.lock"]:
            with self.subTest(branch=branch), self.assertRaises(QueueError):
                validate(queue(packet(target_branch=branch)))

    def test_promotion_needs_attached_evidence_references(self):
        with self.assertRaisesRegex(QueueError, "evidence"):
            validate(queue(packet(state="promotion-ready")))
        self.assertEqual(validate(queue(packet(state="promotion-ready", evidence=receipt()))), 1)
        for bad in [receipt(commit_sha="main"), receipt(ci_run_id=True), receipt(ci_attempt=0)]:
            with self.assertRaises(QueueError):
                validate(queue(packet(state="promotion-ready", evidence=bad)))

    def test_no_credentials_account_urls_commands_or_fallback_fields(self):
        for field in ["api_key", "account_url", "command", "prompt", "fallback_provider"]:
            with self.subTest(field=field), self.assertRaisesRegex(QueueError, "unexpected fields"):
                validate(queue(review(**{field: "not printed"})))
        with self.assertRaises(QueueError):
            validate(queue(review(read_paths=["https://example.invalid/account"])))
        with self.assertRaises(QueueError):
            validate(queue(packet()) | {"provider_fallback": True})
        with self.assertRaises(QueueError):
            validate(queue(packet()) | {"budget_rub": 1})

    def test_write_paths_are_canonical_app_paths(self):
        for path in ["app/src/../src", "app//src", "app/src\\Else", "/app/src", "scripts/tool.py", "app/*"]:
            with self.subTest(path=path), self.assertRaises(QueueError):
                validate(queue(packet(path=path)))

    def test_duplicate_keys_and_excessive_input_fail_closed(self):
        for data in ['{"version": 1, "version": 2}', " " * 65_537, "NaN", "[" * 1_200]:
            with self.subTest(length=len(data)), self.assertRaises(QueueError):
                decode(data.encode())

    def test_sanity_errors_do_not_echo_payload(self):
        raw = json.dumps(queue(review(command="PRIVATE_TEST_MARKER")))
        with self.assertRaises(QueueError) as result:
            validate(decode(raw.encode()))
        self.assertNotIn("PRIVATE_TEST_MARKER", str(result.exception))
