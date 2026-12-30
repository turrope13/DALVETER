"""D002. Local, single-editor synthetic review desk. No transport or production signer."""
import argparse
import json
import re
import sqlite3
from contextlib import closing
from datetime import date
from hashlib import sha256
from pathlib import Path

from .editorial import queue, decide, field_diff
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
    # Stable subject identity supplements record ID. Never pick an arbitrary source on collision.
    subjects = {}
    collisions = set()
    for key, variants in groups.items():
        for row in variants:
            category, values = row["category"], row["values"]
            if category == "act":
                subject = (values["issuer"], values["number"], values["edition"])
            elif category == "legal_link":
                subject = (values["issuer"], values["citation"], values["clause"], values["kind"])
            elif category in ("hunting", "fishing"):
                subject = tuple(values.get(k) for k in ("species", "season", "sector", "basin", "area"))
            elif category == "ground":
                subject = (values["registry_id"],)
            else:
                continue
            identity = (category, row["region"], row["scope"], *subject)
            other = subjects.setdefault(identity, key)
            if other != key:
                collisions.update((other, key))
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
        if key in collisions or any(other != row for other in variants):
            state = "conflict"
        elif not key.startswith("lab-") or urls != {URL}:
            state = "unverified_source"
        elif row["category"] in ("organization", "legal_link") and any(
                row["values"][name] != URL for name in ("public_site", "business_channel", "url")
                if name in row["values"]):
            state = "unverified_source"
        elif row["category"] == "legal_link" and row["values"]["kind"] == "draft":
            state = "draft"
        elif row["category"] == "directory_price" and not any(
                r["category"] == "organization" for r in groups.get(row["values"]["organization_id"], [])):
            state = "unlinked_price"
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
            if state != "unchanged":
                result[key]["diff"] = field_diff(row, old)
                if state == "conflict":
                    result[key]["sources"] = sorted({r["source"] for r in variants})
        else:
            pending, diff, fingerprint = queue(row, old)
            result[key] = dict(state="review", pending=pending, diff=diff, fingerprint=fingerprint)
    return result


def history(store, region):
    require(region in REGIONS and Path(store).is_file(), "missing desk")
    with closing(sqlite3.connect(store)) as db:
        return [dict(seq=seq, day=day, digest=digest, disposition=action, detail=json.loads(detail))
                for seq, day, digest, action, detail in db.execute(
                    "SELECT seq,day,digest,action,detail FROM audit WHERE region=? ORDER BY seq", (region,))]


def process(store, document, region, day, approvals=None, *, disposition=None, reason=None, expected_digest=None):
    raw, rows = read_local(document)
    require(len(raw) > 0, "missing document")
    with closing(sqlite3.connect(store)) as db, db:
        db.execute("""CREATE TABLE IF NOT EXISTS reviews(
            seq INTEGER PRIMARY KEY, region TEXT, day TEXT, digest TEXT UNIQUE,
            document BLOB, decisions BLOB, snapshot BLOB)""")
        db.execute("""CREATE TABLE IF NOT EXISTS audit(seq INTEGER PRIMARY KEY, region TEXT,
                   day TEXT, digest TEXT, action TEXT, detail BLOB, UNIQUE(region,digest,action))""")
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
        blocked = {k: item["state"] for k, item in items.items() if item["state"] not in ("unchanged", "review")}
        report["coverage"] = dict(observed_ids=len({r["id"] for r in rows}), previous_ids=len(previous),
                                  blocked=blocked, missing=sorted(set(previous) - {r["id"] for r in rows}),
                                  completeness="unknown" if not blocked else "partial",
                                  legal_permission="not_assessed")
        report["queue"] = sorted(k for k, item in items.items() if item["state"] == "review")
        def log(action, detail):
            db.execute("INSERT OR IGNORE INTO audit(region,day,digest,action,detail) VALUES(?,?,?,?,?)",
                       (region, day, digest, action, encode(detail)))
        if disposition is not None:
            require(approvals is None and disposition in ("deferred", "rejected"), "invalid disposition")
            require(isinstance(reason, str) and re.fullmatch(r"[a-z0-9_-]{1,60}", reason), "reason code required")
            require(expected_digest == digest, "stale decision")
            require(not db.execute("SELECT 1 FROM audit WHERE digest=? AND action='rejected'", (digest,)).fetchone(),
                    "already rejected")
            log(disposition, dict(reason=reason, queue=report["queue"], coverage=report["coverage"]))
            return dict(report, disposition=disposition)
        if approvals is None:
            log("observed", dict(queue=report["queue"], coverage=report["coverage"]))
            action = db.execute("SELECT action FROM audit WHERE digest=? AND action!='observed' ORDER BY seq DESC LIMIT 1",
                                (digest,)).fetchone()
            return dict(report, disposition=action[0] if action else "pending")
        require(not db.execute("SELECT 1 FROM audit WHERE digest=? AND action='rejected'", (digest,)).fetchone(),
                "rejected revision")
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
        for row in snapshot.values():
            if row["category"] == "directory_price" and row["status"] == "confirmed":
                org = snapshot[row["values"]["organization_id"]]
                require(org["category"] == "organization" and decision(org, day) == "confirmed",
                        "organization is not current")
        log("accepted", dict(ids=sorted(expected), tickets=[r["review"]["ticket"] for r in changes]))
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
    parser.add_argument("--disposition", choices=("deferred", "rejected"))
    parser.add_argument("--reason")
    parser.add_argument("--expected-digest")
    print(json.dumps(process(**vars(parser.parse_args())), ensure_ascii=False, indent=2))
