"""Local-only reference contract. No listener, networking, credentials, or real model."""
from __future__ import annotations

import asyncio
from collections import Counter
from dataclasses import dataclass
import hashlib
import hmac
import json
import math
import time
import unicodedata
from typing import Callable, Protocol

MAX_REQUEST_BYTES = 4096
MAX_QUESTION_CHARS = 800
MAX_ANSWER_CHARS = 2400
MAX_RESPONSE_BYTES = 16384
MAX_PILOTS = 8
MAX_SOURCES = 8
REVISION = 59


@dataclass(frozen=True)
class Request:
    method: str
    path: str
    content_type: str
    authorization: str | None
    body: bytes


@dataclass(frozen=True)
class Response:
    status: int
    code: str
    answer: str | None = None
    citations: tuple[str, ...] = ()


@dataclass(frozen=True)
class Source:
    id: str
    revision: int
    verified: bool
    label: str


@dataclass(frozen=True)
class Evidence:
    classification: str  # SUPPORTED, INSUFFICIENT, HIGH_RISK; mock only
    source_ids: tuple[str, ...] = ()


class Model(Protocol):
    def available(self) -> bool: ...
    async def infer(self, question: str, sources: tuple[Source, ...]) -> object: ...


class Gateway:
    def __init__(
        self,
        *,
        pilot_digests: tuple[bytes, ...],
        source_registry: tuple[Source, ...],
        retrieve: Callable[[str], Evidence],
        model: Model,
        clock: Callable[[], float] = time.monotonic,
        global_limit: int = 8,
        per_pilot_limit: int = 4,
        window: float = 60.0,
        deadline: float = 2.0,
    ) -> None:
        if not (1 <= len(pilot_digests) <= MAX_PILOTS):
            raise ValueError("finite pilot policy")
        if any(type(x) is not bytes or len(x) != 32 for x in pilot_digests) or len(set(pilot_digests)) != len(pilot_digests):
            raise ValueError("unique fixed-size digests required")
        if not (1 <= per_pilot_limit <= global_limit <= 100 and 0 < window <= 3600 and 0 < deadline <= 120):
            raise ValueError("finite limits required")
        if not (1 <= len(source_registry) <= 1000 and len({s.id for s in source_registry}) == len(source_registry)):
            raise ValueError("finite unique source fixture")
        if any(type(s.id) is not str or not (1 <= len(s.id) <= 96 and s.id.isascii() and all(c.isalnum() or c in "-_." for c in s.id)) or
               type(s.label) is not str or not (1 <= len(s.label) <= 256) for s in source_registry):
            raise ValueError("bounded source fixture")
        self._digests = pilot_digests
        self._sources = {s.id: s for s in source_registry}
        self._retrieve = retrieve
        self._model = model
        self._clock = clock
        self._global_limit = global_limit
        self._per_limit = per_pilot_limit
        self._window = window
        self._deadline = deadline
        self._window_start: float | None = None
        self._global_count = 0
        self._pilot_counts = [0] * len(pilot_digests)
        self._active: asyncio.Task | None = None
        self._status_counts: Counter[str] = Counter()
        self._elapsed_ms = 0  # bounded aggregate, not a per-request log

    def metrics(self) -> dict[str, object]:
        return {"counts": dict(self._status_counts), "elapsed_ms_total": self._elapsed_ms,
                "active": int(self._active is not None)}

    @staticmethod
    def _duplicate_checked(pairs: list[tuple[str, object]]) -> dict[str, object]:
        result: dict[str, object] = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("duplicate key")
            result[key] = value
        return result

    @staticmethod
    def _reject_constant(_value: str) -> None:
        raise ValueError("nonfinite JSON value")

    def _pilot(self, authorization: str | None) -> int | None:
        if type(authorization) is not str or not (23 <= len(authorization) <= 135) or not authorization.startswith("Bearer "):
            return None
        token = authorization[7:]
        if not (16 <= len(token) <= 128 and token.isascii() and all(33 <= ord(c) <= 126 for c in token)):
            return None
        digest = hashlib.sha256(token.encode("ascii")).digest()
        # Finite complete scan; no raw credential retained.
        matches = [i for i, candidate in enumerate(self._digests) if hmac.compare_digest(digest, candidate)]
        return matches[0] if len(matches) == 1 else None

    def _take_budget(self, pilot: int) -> bool:
        now = self._clock()
        if not math.isfinite(now):
            return False
        if self._window_start is None:
            self._window_start = now
        if now < self._window_start:
            return False  # monotonic clock contract violation
        if now - self._window_start >= self._window:
            self._window_start = now
            self._global_count = 0
            self._pilot_counts[:] = [0] * len(self._pilot_counts)
        if self._global_count >= self._global_limit or self._pilot_counts[pilot] >= self._per_limit:
            return False
        self._global_count += 1
        self._pilot_counts[pilot] += 1
        return True

    def _parse(self, request: Request) -> str:
        if request.method != "POST" or request.path != "/v1/ask" or request.content_type not in ("application/json", "application/json; charset=utf-8"):
            raise ValueError("request envelope")
        if type(request.body) is not bytes:
            raise ValueError("body type")
        if len(request.body) > MAX_REQUEST_BYTES:
            raise OverflowError("body bound")
        obj = json.loads(request.body.decode("utf-8", errors="strict"),
                         object_pairs_hook=self._duplicate_checked, parse_constant=self._reject_constant)
        if type(obj) is not dict or set(obj) != {"question"} or type(obj["question"]) is not str:
            raise ValueError("schema")
        question = obj["question"]
        if not (1 <= len(question) <= MAX_QUESTION_CHARS and question == question.strip()):
            raise ValueError("question bound or whitespace")
        if any(unicodedata.category(c).startswith("C") or c in "\r\n" for c in question):
            raise ValueError("control")
        return question

    def _finish_task(self, task: asyncio.Task) -> None:
        # A timed-out/stubborn adapter retains admission until ACTUAL task completion.
        if self._active is task:
            self._active = None
        if not task.cancelled():
            task.exception()  # consume failure, never log exception contents

    def _validate_model(self, raw: object, sources: tuple[Source, ...]) -> Response:
        if type(raw) is not dict or set(raw) != {"answer", "citations"}:
            return Response(503, "MODEL_INVALID")
        answer, citations = raw["answer"], raw["citations"]
        if type(answer) is not str or not (1 <= len(answer) <= MAX_ANSWER_CHARS) or answer != answer.strip():
            return Response(503, "MODEL_INVALID")
        if any(unicodedata.category(c).startswith("C") and c not in "\n\t" for c in answer):
            return Response(503, "MODEL_INVALID")
        if type(citations) is not list or not (1 <= len(citations) <= MAX_SOURCES) or any(type(c) is not str for c in citations):
            return Response(503, "MODEL_INVALID")
        if len(set(citations)) != len(citations) or not set(citations) <= {s.id for s in sources}:
            return Response(503, "MODEL_INVALID")
        try:
            encoded = json.dumps({"answer": answer, "citations": citations}, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
        except (UnicodeError, ValueError):
            return Response(503, "MODEL_INVALID")
        if len(encoded) > MAX_RESPONSE_BYTES:
            return Response(503, "MODEL_INVALID")
        return Response(200, "OK", answer, tuple(citations))

    async def _handle(self, request: Request) -> Response:
        pilot = self._pilot(request.authorization)
        if pilot is None:
            return Response(401, "AUTH_REQUIRED")
        if not self._take_budget(pilot):
            return Response(429, "RATE_LIMIT")
        try:
            question = self._parse(request)
        except OverflowError:
            return Response(413, "REQUEST_TOO_LARGE")
        except (ValueError, UnicodeError, RecursionError):
            return Response(400, "INVALID_REQUEST")
        if self._active is not None:
            return Response(429, "OVERLOADED")
        try:
            if not self._model.available():
                return Response(503, "MODEL_UNAVAILABLE")
            evidence = self._retrieve(question)
            if type(evidence) is not Evidence:
                return Response(503, "EVIDENCE_UNAVAILABLE")
            if evidence.classification == "HIGH_RISK":
                return Response(422, "RISK_REFUSED")
            if evidence.classification != "SUPPORTED" or type(evidence.source_ids) is not tuple or not (1 <= len(evidence.source_ids) <= MAX_SOURCES):
                return Response(422, "INSUFFICIENT_EVIDENCE")
            if any(type(i) is not str for i in evidence.source_ids) or len(set(evidence.source_ids)) != len(evidence.source_ids):
                return Response(422, "INSUFFICIENT_EVIDENCE")
            sources = tuple(self._sources.get(i) for i in evidence.source_ids)
            if any(s is None or s.revision != REVISION or s.verified is not True for s in sources):
                return Response(422, "INSUFFICIENT_EVIDENCE")
        except Exception:
            return Response(503, "EVIDENCE_UNAVAILABLE")
        # No await before admission: one asyncio loop, no queue, no thread safety claim.
        task = asyncio.create_task(self._model.infer(question, sources))
        self._active = task
        task.add_done_callback(self._finish_task)
        try:
            done, _ = await asyncio.wait((task,), timeout=self._deadline)
        except asyncio.CancelledError:
            task.cancel()
            raise
        if not done:
            task.cancel()
            return Response(504, "DEADLINE")
        try:
            raw = task.result()
        except (Exception, asyncio.CancelledError):
            return Response(503, "MODEL_UNAVAILABLE")
        finally:
            self._finish_task(task)
        return self._validate_model(raw, sources)

    async def handle(self, request: Request) -> Response:
        # Fixed finite status keys only; no per-request log list or content.
        start = time.monotonic()
        code = "CALLER_CANCELLED"
        try:
            response = await self._handle(request)
            code = response.code
            return response
        except asyncio.CancelledError:
            raise
        except Exception:
            code = "INTERNAL_ERROR"
            return Response(503, code)
        finally:
            self._status_counts[code] = min(self._status_counts[code] + 1, 2**63 - 1)
            elapsed = max(0, int((time.monotonic() - start) * 1000))
            self._elapsed_ms = min(self._elapsed_ms + elapsed, 2**63 - 1)
