"""D002. Local, single-editor synthetic review desk. No transport or production signer."""
import argparse
import json
import sqlite3
from contextlib import closing
from datetime import date
from hashlib import sha256
from pathlib import Path

from .editorial import queue, decide
from .model import REGIONS, decision, require, validate
from .packages import encode, MAX_BYTES, MAX_ROWS

URL = "https://example.org/d001/fixture"


def unique(items):
    result = dict(items)
    require(len(items) == len(result), "duplicate JSON member")
    return result


def read_local(path):
    path = Path(path)
    require(path.is_file() and not path.is_symlink(), "regular local file required")
    with path.open("rb") as stream:
        raw = stream.read(MAX_BYTES + 1)
    require(len(raw) <= MAX_BYTES, "document too large")
    return raw, json.loads(raw.decode("utf-8"), object_pairs_hook=unique)


def inspect(rows, previous, region, day):
    require(region in REGIONS and date.fromisoformat(day).isoformat() == day, "bad context")
    require(isinstance(rows, list) and 0 < len(rows) <= MAX_ROWS, "empty or large snapshot")
    groups = {}
    for raw in rows:
        require(isinstance(raw, dict), "record required")
        # Never inherit approval or evidence from a submitted document.
        row = validate(dict(raw, status="discovered", review=None))
        groups.setdefault(row["id"], []).append(row)
    result = {}
    for key in sorted(set(previous) | set(groups)):
        old = previous.get(key)
        variants = groups.get(key, [])
        if not variants:
            result[key] = {"state": "missing", "action": "retain"}
            continue
        row = variants[0]
        urls = {row["source"], *(v["url"] for v in row["origin"].values())}
        state = None
        if any(other != row for other in variants):
            state = "conflict"
        elif not key.startswith("lab-") or urls != {URL}:
            state = "unverified_source"
        elif row["region"] != region:
            state = "outside_region"
        elif old and any(row[k] != old[k] for k in ("category", "scope", "region")):
            state = "scope_conflict"
        elif max(row["published"], row["checked"], row["effective"]) > day:
            state = "future"
        elif min(row["fresh_until"], row["ends"] or "9999-12-31") < day:
            state = "stale"
        elif old and row == dict(old, status="discovered", review=None):
            state = "unchanged"
        elif old and (row["version"] <= old["version"] or row["checked"] < old["checked"]):
            state = "conflict"
        if state:
            result[key] = {"state": state, "action": "retain"}
        else:
            pending, diff, fingerprint = queue(row, old)
            result[key] = dict(state="review", pending=pending, diff=diff, fingerprint=fingerprint)
    return result


def process(store, document, region, day, approvals=None):
    raw, rows = read_local(document)
    require(len(raw) > 0, "missing document")
    with closing(sqlite3.connect(store)) as db, db:
        db.execute("""CREATE TABLE IF NOT EXISTS reviews(
            seq INTEGER PRIMARY KEY, region TEXT, day TEXT, digest TEXT UNIQUE,
            document BLOB, decisions BLOB, snapshot BLOB)""")
        db.execute("BEGIN IMMEDIATE")
        last = db.execute("SELECT digest,snapshot,day FROM reviews WHERE region=? ORDER BY seq DESC LIMIT 1",
                          (region,)).fetchone()
        previous = json.loads(last[1]) if last else {}
        require(not last or day >= last[2], "clock predates last approval")
        items = inspect(rows, previous, region, day)
        context = dict(region=region, day=day, document=sha256(raw).hexdigest(),
                       baseline=last[0] if last else None, snapshot=sha256(encode(previous)).hexdigest())
        digest = sha256(encode(context)).hexdigest()
        report = dict(context, digest=digest, items=items, committed=False,
                      prior_state={k: decision(v, day) for k, v in previous.items()})
        if approvals is None:
            return report
        evidence_bytes, batch = read_local(approvals)
        require(isinstance(batch, dict) and set(batch) == {"digest", "decisions"}
                and batch["digest"] == digest, "review does not match document, date or baseline")
        require(all(item["state"] in ("review", "unchanged") for item in items.values()), "quarantine")
        expected = {key for key, item in items.items() if item["state"] == "review"}
        choices = batch["decisions"]
        require(expected and isinstance(choices, dict) and expected == set(choices), "partial or empty review")
        snapshot = previous.copy()
        changes = []
        for key in sorted(expected):
            choice = choices[key]
            require(isinstance(choice, dict) and set(choice) == {"status", "fingerprint", "review"},
                    "invalid decision")
            require(choice["status"] in ("confirmed", "cancelled"), "explicit disposition required")
            require(choice["status"] != "cancelled" or key in previous, "unknown cancellation")
            evidence = choice["review"]
            require(isinstance(evidence, dict) and evidence.get("proof") == URL, "untrusted proof")
            approved = decide(items[key]["pending"], choice["fingerprint"], choice["status"], evidence)
            require(decision(approved, day) == choice["status"], "not current")
            snapshot[key] = approved
            changes.append(approved)
        db.execute("INSERT INTO reviews(region,day,digest,document,decisions,snapshot) VALUES(?,?,?,?,?,?)",
                   (region, day, digest, raw, evidence_bytes, encode(snapshot)))
        return dict(report, committed=True, changes=changes)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("store", type=Path)
    parser.add_argument("document", type=Path)
    parser.add_argument("--region", required=True)
    parser.add_argument("--day", required=True)
    parser.add_argument("--approvals", type=Path)
    print(json.dumps(process(**vars(parser.parse_args())), ensure_ascii=False, indent=2))
