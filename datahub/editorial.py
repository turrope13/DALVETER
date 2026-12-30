"""Offline change queue. Only a separate, trusted human review process supplies decisions."""
from hashlib import sha256
from .model import validate, require
from .packages import encode


def queue(candidate, previous=None):
    row = validate(dict(candidate, status="discovered", review=None))
    if previous:
        validate(previous)
        require(row["id"] == previous["id"] and row["category"] == previous["category"]
                and row["version"] > previous["version"], "identity or edition mismatch")
    diff = field_diff(row, previous)
    pending = dict(row, status="review")
    return pending, diff, sha256(encode(pending)).hexdigest()


def decide(pending, fingerprint, status, evidence):
    require(pending["status"] == "review" and pending["review"] is None, "outside review")
    require(sha256(encode(pending)).hexdigest() == fingerprint, "candidate changed")
    require(status in ("confirmed", "cancelled", "conflict", "stale"), "unsupported disposition")
    return validate(dict(pending, status=status, review=evidence))


def field_diff(row, previous=None):
    return {k: {"from": (previous or {}).get(k), "to": v} for k, v in row.items()
            if k not in ("status", "review") and (previous or {}).get(k) != v}
