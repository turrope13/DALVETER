"""Manual, offline acceptance receipts. No dispatch, provider calls, Git writes or fallback."""
from contextlib import closing
from dataclasses import dataclass
import json
import re
import sqlite3
import time

import dalveter_lane_reservation as lane

_APP_ID = 0x44565152
_SCHEMA = "CREATE TABLE receipt (task TEXT PRIMARY KEY, payload TEXT NOT NULL)"
_ALIAS = re.compile(r"[a-z][a-z0-9-]{0,31}\Z")
_STATUSES = {"accepted", "blocked", "rejected"}
_MAX_AGE = 15 * 60


class ReceiptError(ValueError):
    """A scope, quota, evidence or ledger check could not be confirmed."""


@dataclass(frozen=True)
class ManualQuota:
    provider: str
    observed_unix: int
    remaining_percent: int
    free_confirmed: bool
    paid_fallback: bool


@dataclass(frozen=True)
class SourceOnlyEvidence:
    # Operator attestation. These IDs are not looked up or verified online.
    source: str
    run_id: int
    job_id: int


def require_free_quota(allowed_providers, snapshot, *, now_unix=None):
    """Only policy-check a manual snapshot. Never reserve, claim, or consume a real quota."""
    if now_unix is None:
        now_unix = int(time.time())
    if not isinstance(allowed_providers, (set, frozenset)) or not allowed_providers or any(
        type(alias) is not str or not _ALIAS.fullmatch(alias) for alias in allowed_providers
    ):
        raise ReceiptError("no valid manual provider allowlist")
    if type(snapshot) is not ManualQuota or type(snapshot.provider) is not str or snapshot.provider not in allowed_providers:
        raise ReceiptError("no approved manual quota snapshot")
    if (type(snapshot.observed_unix) is not int or type(now_unix) is not int
            or not 0 < snapshot.observed_unix <= now_unix
            or now_unix - snapshot.observed_unix > _MAX_AGE
            or type(snapshot.remaining_percent) is not int or not 10 < snapshot.remaining_percent <= 100
            or snapshot.free_confirmed is not True or snapshot.paid_fallback is not False):
        raise ReceiptError("quota unavailable, stale, below threshold or not confirmed free")


def accepted_branch(task):
    lane._task(task)
    return "validation/dot-queue-" + task


def _commit_on_branch(repo, branch, source):
    observed = lane._git(repo, "rev-parse", "--verify", "refs/heads/" + branch).stdout
    if observed != source.encode("ascii") + b"\n":
        raise ReceiptError("accepted branch does not name the exact candidate")


def _open(path):
    conn = sqlite3.connect(path.as_uri() + "?mode=rwc", uri=True, isolation_level=None, timeout=5)
    try:
        conn.execute("PRAGMA trusted_schema=OFF")
        conn.execute("BEGIN IMMEDIATE")
        (app_id,) = conn.execute("PRAGMA application_id").fetchone()
        schema = conn.execute("SELECT type,name,sql FROM sqlite_schema WHERE name NOT LIKE 'sqlite_%'").fetchall()
        if app_id == 0 and not schema:
            conn.execute(_SCHEMA)
            conn.execute(f"PRAGMA application_id={_APP_ID}")
        elif app_id != _APP_ID or schema != [("table", "receipt", _SCHEMA)]:
            raise ReceiptError("not an unmodified DALVETER receipt ledger")
        return conn
    except BaseException:
        conn.close()
        raise


def record_receipt(repo, lanes, ledger, *, task, verified_base, source, status,
                   evidence=None, allowed_providers=frozenset(), quota=None, now_unix=None):
    """Save immutable task metadata only. Caller owns a private checkout and ledger directory."""
    if type(task) is not str or type(verified_base) is not str or type(source) is not str:
        raise ReceiptError("invalid task or commit pins")
    if type(status) is not str or status not in _STATUSES:
        raise ReceiptError("unsupported terminal status")
    if status == "accepted":
        require_free_quota(allowed_providers, quota, now_unix=now_unix)
        if (type(evidence) is not SourceOnlyEvidence or type(evidence.source) is not str
                or evidence.source != source or any(type(x) is not int or not 0 < x < 2**63
                                                    for x in (evidence.run_id, evidence.job_id))):
            raise ReceiptError("accepted receipt requires same-SHA numeric source-only evidence")
        proof = {"kind": "operator-source-only", "run": evidence.run_id, "job": evidence.job_id}
    else:
        if evidence is not None:
            raise ReceiptError("no acceptance evidence for a non-accepted receipt")
        proof = None

    branch = accepted_branch(task) if status == "accepted" else None
    lane.verify(repo, lanes, task, verified_base, source)
    root, git_dir = lane._worktree(repo)
    ledger = lane._ledger_path(ledger, root, git_dir)
    payload = {"task": task, "verified_base": verified_base, "source": source,
               "accepted_branch": branch, "status": status, "evidence": proof}
    encoded = json.dumps(payload, sort_keys=True, separators=(",", ":"))
    try:
        with closing(_open(ledger)) as conn:
            if branch is not None:
                _commit_on_branch(root, branch, source)
            row = conn.execute("SELECT payload FROM receipt WHERE task=?", (task,)).fetchone()
            if row is None:
                conn.execute("INSERT INTO receipt VALUES (?,?)", (task, encoded))
            elif row != (encoded,):
                raise ReceiptError("task receipt is immutable")
            conn.commit()
    except sqlite3.Error as exc:
        raise ReceiptError("cannot save the local receipt ledger") from exc
    return payload
