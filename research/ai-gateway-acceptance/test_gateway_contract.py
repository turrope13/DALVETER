import asyncio
import hashlib
import json
import unittest

from gateway_contract import Gateway, Request, Source, Evidence

# Artificial test strings only. Never production credentials.
A = "SYNTHETIC_PILOT_ALPHA_001"
B = "SYNTHETIC_PILOT_BRAVO_002"
C = "SYNTHETIC_PILOT_CHARLIE_003"
SOURCES = (
    Source("R59-verified-a", 59, True, "Synthetic verified source A"),
    Source("R59-verified-b", 59, True, "Synthetic verified source B"),
    Source("R59-partial", 59, False, "Synthetic partial source"),
    Source("R58-stale", 58, True, "Synthetic stale revision"),
)


def request(question="Что взять в поход?", token=A, **kw):
    args = dict(method="POST", path="/v1/ask", content_type="application/json; charset=utf-8",
                authorization=None if token is None else "Bearer " + token,
                body=json.dumps({"question": question}, ensure_ascii=False).encode())
    args.update(kw)
    return Request(**args)


class Clock:
    def __init__(self):
        self.now = 10.0

    def __call__(self):
        return self.now


class Retriever:
    def __init__(self):
        self.calls = 0
        self.evidence = Evidence("SUPPORTED", ("R59-verified-a",))

    def __call__(self, _question):
        self.calls += 1
        return self.evidence


class Model:
    def __init__(self):
        self.calls = 0
        self.health_calls = 0
        self.healthy = True
        self.started = asyncio.Event()
        self.release = asyncio.Event()
        self.cancelled = asyncio.Event()
        self.exited = asyncio.Event()
        self.hold = False
        self.stubborn = False
        self.fail = False
        self.output = {"answer": "Синтетический ответ.", "citations": ["R59-verified-a"]}

    def available(self):
        self.health_calls += 1
        return self.healthy

    async def infer(self, _question, _sources):
        self.calls += 1
        self.started.set()
        try:
            if self.hold:
                try:
                    await self.release.wait()
                except asyncio.CancelledError:
                    self.cancelled.set()
                    if not self.stubborn:
                        raise
                    await self.release.wait()
            if self.fail:
                raise RuntimeError("SYNTHETIC_SENSITIVE_EXCEPTION")
            return self.output
        finally:
            self.exited.set()


class ContractTests(unittest.IsolatedAsyncioTestCase):
    def make(self, **kw):
        self.clock, self.retriever, self.model = Clock(), Retriever(), Model()
        args = dict(pilot_digests=tuple(hashlib.sha256(t.encode()).digest() for t in (A, B, C)),
                    source_registry=SOURCES, retrieve=self.retriever, model=self.model,
                    clock=self.clock, global_limit=100, per_pilot_limit=100, deadline=.1)
        args.update(kw)
        self.gateway = Gateway(**args)
        return self.gateway

    async def invoke(self, **kw):
        return await self.gateway.handle(request(**kw))

    async def test_auth_before_all_work(self):
        self.make()
        for token in (None, "wrong", "unknown_synthetic_token_123"):
            self.assertEqual((await self.invoke(token=token)).code, "AUTH_REQUIRED")
        self.assertEqual((self.retriever.calls, self.model.health_calls, self.model.calls), (0, 0, 0))
        self.assertEqual(self.gateway.metrics()["counts"], {"AUTH_REQUIRED": 3})

    async def test_strict_envelope_and_schema(self):
        self.make()
        invalid = [
            dict(method="GET"), dict(path="/api/tags"), dict(content_type="text/plain"),
            dict(body=b'{"question":"x","extra":true}'), dict(body=b'{"question":"x","question":"y"}'),
            dict(body=b'{"question":42}'), dict(body=b'{"question":NaN}'), dict(body=b'[]'),
            dict(body=b'{"question":"\xff"}'), dict(body=b'{"question":"x"} trailing'),
            dict(question=""), dict(question=" leading"), dict(question="x\ny"), dict(question="x\u0000y"),
            dict(question="x\u200by"), dict(question="x"*801), dict(body=b"["*2000+b"]"*2000),
        ]
        for row in invalid:
            with self.subTest(row=list(row)):
                self.assertEqual((await self.invoke(**row)).code, "INVALID_REQUEST")
        self.assertEqual((self.retriever.calls, self.model.calls, self.model.health_calls), (0, 0, 0))

    async def test_request_bound(self):
        self.make()
        self.assertEqual((await self.invoke(body=b"x"*4097)).code, "REQUEST_TOO_LARGE")
        self.assertEqual(self.model.calls, 0)
        self.assertEqual((await self.invoke(question="я"*800)).code, "OK")
        self.assertEqual(self.model.calls, 1)

    async def test_verified_cyrillic_mock_response(self):
        self.make()
        response = await self.invoke()
        self.assertEqual((response.status, response.code, response.answer, response.citations),
                         (200, "OK", "Синтетический ответ.", ("R59-verified-a",)))

    async def test_rate_global_and_per_pilot_fixed_window(self):
        self.make(global_limit=3, per_pilot_limit=2, window=60)
        self.assertEqual((await self.invoke(token=A)).code, "OK")
        self.assertEqual((await self.invoke(token=A)).code, "OK")
        self.assertEqual((await self.invoke(token=A)).code, "RATE_LIMIT")
        self.assertEqual((await self.invoke(token=B)).code, "OK")
        self.assertEqual((await self.invoke(token=C)).code, "RATE_LIMIT")
        self.assertEqual(self.model.calls, 3)
        self.clock.now += 59
        self.assertEqual((await self.invoke(token=C)).code, "RATE_LIMIT")
        self.clock.now += 1
        self.assertEqual((await self.invoke(token=C)).code, "OK")
        self.assertEqual(self.model.calls, 4)

    async def test_invalid_authenticated_request_consumes_budget_not_model(self):
        self.make(global_limit=1, per_pilot_limit=1)
        self.assertEqual((await self.invoke(question="")).code, "INVALID_REQUEST")
        self.assertEqual((await self.invoke()).code, "RATE_LIMIT")
        self.assertEqual(self.model.calls, 0)

    async def test_busy_rejected_no_health_retrieval_or_queue(self):
        self.make()
        self.model.hold = True
        running = asyncio.create_task(self.invoke())
        try:
            await asyncio.wait_for(self.model.started.wait(), 1)
            for _ in range(5):
                self.assertEqual((await self.invoke(token=B)).code, "OVERLOADED")
            self.assertEqual((self.model.calls, self.model.health_calls, self.retriever.calls), (1, 1, 1))
            self.assertEqual(self.gateway.metrics()["active"], 1)
        finally:
            self.model.release.set()
            result = await running
        self.assertEqual(result.code, "OK")
        self.assertEqual(self.gateway.metrics()["active"], 0)

    async def test_timeout_cooperative_releases_only_after_exit(self):
        self.make(deadline=.02)
        self.model.hold = True
        self.assertEqual((await asyncio.wait_for(self.invoke(), 1)).code, "DEADLINE")
        await asyncio.wait_for(self.model.exited.wait(), 1)
        await asyncio.sleep(0)  # allow terminal callback, no time extension
        self.assertEqual(self.gateway.metrics()["active"], 0)
        self.assertTrue(self.model.cancelled.is_set())
        self.model.hold = False
        self.assertEqual((await self.invoke()).code, "OK")

    async def test_stubborn_timeout_retains_reservation(self):
        self.make(deadline=.02)
        self.model.hold = self.model.stubborn = True
        try:
            self.assertEqual((await asyncio.wait_for(self.invoke(), 1)).code, "DEADLINE")
            await asyncio.wait_for(self.model.cancelled.wait(), 1)
            self.assertFalse(self.model.exited.is_set())
            self.assertEqual(self.gateway.metrics()["active"], 1)
            self.assertEqual((await self.invoke(token=B)).code, "OVERLOADED")
            self.assertEqual(self.model.calls, 1)
        finally:
            self.model.release.set()
            await asyncio.wait_for(self.model.exited.wait(), 1)
            await asyncio.sleep(0)
        self.assertEqual(self.gateway.metrics()["active"], 0)
        self.model.hold = False
        self.assertEqual((await self.invoke()).code, "OK")

    async def test_caller_cancellation_stubborn_keeps_busy(self):
        self.make()
        self.model.hold = self.model.stubborn = True
        running = asyncio.create_task(self.invoke())
        try:
            await asyncio.wait_for(self.model.started.wait(), 1)
            running.cancel()
            with self.assertRaises(asyncio.CancelledError):
                await running
            await asyncio.wait_for(self.model.cancelled.wait(), 1)
            self.assertEqual((await self.invoke(token=B)).code, "OVERLOADED")
            self.assertEqual(self.gateway.metrics()["active"], 1)
        finally:
            self.model.release.set()
            await asyncio.wait_for(self.model.exited.wait(), 1)
            await asyncio.sleep(0)
        self.assertEqual(self.gateway.metrics()["active"], 0)
        self.assertEqual(self.gateway.metrics()["counts"]["CALLER_CANCELLED"], 1)

    async def test_health_and_exception_typed(self):
        self.make()
        self.model.healthy = False
        self.assertEqual((await self.invoke()).code, "MODEL_UNAVAILABLE")
        self.assertEqual((self.retriever.calls, self.model.calls), (0, 0))
        self.model.healthy = True
        self.model.fail = True
        self.assertEqual((await self.invoke()).code, "MODEL_UNAVAILABLE")
        self.assertEqual(self.gateway.metrics()["active"], 0)
        self.model.fail = False
        self.assertEqual((await self.invoke()).code, "OK")

    async def test_insufficient_partial_stale_unknown_and_risk_refuse_before_inference(self):
        self.make()
        for evidence in (
            Evidence("INSUFFICIENT"), Evidence("SUPPORTED", ()), Evidence("SUPPORTED", ("R59-partial",)),
            Evidence("SUPPORTED", ("R58-stale",)), Evidence("SUPPORTED", ("unknown",)),
            Evidence("SUPPORTED", ("R59-verified-a", "R59-verified-a")),
            Evidence("SUPPORTED", ("R59-verified-a", "R59-partial")),
        ):
            self.retriever.evidence = evidence
            self.assertEqual((await self.invoke()).code, "INSUFFICIENT_EVIDENCE")
        self.retriever.evidence = Evidence("HIGH_RISK", ("R59-verified-a",))
        self.assertEqual((await self.invoke(question="Synthetic high-risk question")).code, "RISK_REFUSED")
        self.assertEqual(self.model.calls, 0)

    async def test_citations_allowlist_and_response_schema(self):
        self.make()
        for output in (
            {"answer":"x", "citations":[]}, {"answer":"x", "citations":["R59-verified-b"]},
            {"answer":"x", "citations":["R59-partial"]}, {"answer":"x", "citations":["R59-verified-a"]*2},
            {"answer":"x", "citations":["https://invalid.example"]},
            {"answer":"x", "citations":[["R59-verified-a"]]},
            {"answer":"x", "citations":["R59-verified-a"], "extra":"x"},
            {"answer":"x"*2401, "citations":["R59-verified-a"]},
            {"answer":"x\u0000y", "citations":["R59-verified-a"]},
            {"answer":42, "citations":["R59-verified-a"]},
        ):
            self.model.output = output
            self.assertEqual((await self.invoke()).code, "MODEL_INVALID")
        self.assertEqual(self.gateway.metrics()["active"], 0)
        self.model.output = {"answer":"я"*2400, "citations":["R59-verified-a"]}
        self.assertEqual((await self.invoke()).code, "OK")

    async def test_metrics_no_sensitive_content(self):
        self.make()
        secret_question = "SYNTHETIC_PRIVATE_QUESTION_001"
        secret_answer = "SYNTHETIC_PRIVATE_ANSWER_002"
        self.model.output = {"answer":secret_answer, "citations":["R59-verified-a"]}
        self.assertEqual((await self.invoke(question=secret_question)).answer, secret_answer)
        self.model.fail = True
        self.assertEqual((await self.invoke(question=secret_question)).code, "MODEL_UNAVAILABLE")
        output = json.dumps(self.gateway.metrics())
        for s in (A, B, C, secret_question, secret_answer, "SYNTHETIC_SENSITIVE_EXCEPTION"):
            self.assertNotIn(s, output)
        self.assertEqual(set(self.gateway.metrics()), {"counts", "elapsed_ms_total", "active"})

    async def test_finite_policy_state_and_clock_regression(self):
        self.make(global_limit=8, per_pilot_limit=4)
        self.assertEqual((await self.invoke()).code, "OK")
        self.clock.now -= 1
        self.assertEqual((await self.invoke()).code, "RATE_LIMIT")
        self.assertEqual(len(self.gateway._pilot_counts), 3)
        with self.assertRaises(ValueError):
            Gateway(pilot_digests=(b"x"*32,)*9, source_registry=SOURCES,
                    retrieve=self.retriever, model=self.model)


if __name__ == "__main__":
    unittest.main()
