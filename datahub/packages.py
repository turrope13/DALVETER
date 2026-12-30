"""Detached signatures. The verification key always comes from outside the bundle."""
import hashlib
import json
import sqlite3
from contextlib import closing
from datetime import date
from pathlib import Path
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import ec
from .model import decision, require, validate

MAX_BYTES = 4 * 1024 * 1024
MAX_ROWS = 2000
LIMITS = {"manifest.json": 2048, "payload.json": MAX_BYTES, "signature.der": 80}
SIGN = ec.ECDSA(hashes.SHA256())


def encode(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"), sort_keys=True,
                      allow_nan=False).encode("utf-8")


def _rows(rows, day):
    require(type(rows) is list and 0 < len(rows) <= MAX_ROWS, "row count")
    ids = set()
    for r in rows:
        require(decision(r, day) in ("confirmed", "cancelled"), "no current editorial approval")
        require(r["category"] != "legal_link" or r["values"]["kind"] != "draft", "draft excluded")
        require(r["id"] not in ids, "duplicate stable id")
        ids.add(r["id"])


def _manifest(rows, payload, version, base, day):
    require(type(version) is int and type(base) is int and 0 <= base < version <= 2147483647,
            "non-monotone version")
    require(date.fromisoformat(day).isoformat() == day and len(payload) <= MAX_BYTES, "date or size")
    _rows(rows, day)
    return encode(dict(schema=1, algorithm="SHA256withECDSA-P256", mode="delta" if base else "full",
                       version=version, base=base, count=len(rows), issued=day, size=len(payload),
                       sha256=hashlib.sha256(payload).hexdigest()))


def build(rows, version, base, day, signer):
    """The caller supplies an editorial signing boundary. No key files are opened here."""
    payload = encode(rows)
    manifest = _manifest(rows, payload, version, base, day)
    return {"manifest.json": manifest, "payload.json": payload, "signature.der": signer(manifest)}


def verify(parts, trusted, today):
    require(set(parts) == set(LIMITS) and all(0 < len(parts[k]) <= v for k, v in LIMITS.items()), "parts")
    require(isinstance(trusted, ec.EllipticCurvePublicKey) and isinstance(trusted.curve, ec.SECP256R1),
            "untrusted algorithm")
    raw, payload = parts["manifest.json"], parts["payload.json"]
    trusted.verify(parts["signature.der"], raw, SIGN)
    m, rows = json.loads(raw), json.loads(payload)
    require(encode(rows) == payload and raw == _manifest(rows, payload, m["version"], m["base"], m["issued"]),
            "noncanonical, damaged or incompatible")
    require(m["issued"] <= today, "future package")
    _rows(rows, today)
    return m, rows


def read(directory):
    parts = {}
    for key, limit in LIMITS.items():
        with (Path(directory) / key).open("rb") as stream:
            parts[key] = stream.read(limit + 1)
    return parts


def _db(path):
    db = sqlite3.connect(path)
    db.executescript("""
    CREATE TABLE IF NOT EXISTS hub(id INTEGER PRIMARY KEY CHECK(id=1), version INTEGER, high INTEGER,
      body BLOB, previous_version INTEGER, previous BLOB);
    INSERT OR IGNORE INTO hub VALUES(1,0,0,'{}',NULL,NULL);
    """)
    return db


def current(path):
    with closing(_db(path)) as db:
        v, rows = db.execute("SELECT version,body FROM hub").fetchone()
        return v, json.loads(rows)


def apply(path, parts, trusted, today, before_commit=lambda: None):
    manifest, changes = verify(parts, trusted, today)
    with closing(_db(path)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        v, high, raw = db.execute("SELECT version,high,body FROM hub").fetchone()
        require(manifest["version"] > high and manifest["base"] in (0, v), "base mismatch or replay")
        rows = json.loads(raw)
        if not manifest["base"]:
            require(rows.keys() <= {r["id"] for r in changes}, "missing records are not cancellations")
        diff = []
        for r in changes:
            old = rows.get(r["id"])
            if old == r:
                continue
            if old:
                require(r["version"] > old["version"] and r["category"] == old["category"],
                        "conflicting edition")
            require(old or r["status"] != "cancelled", "unknown cancellation")
            rows[r["id"]] = r
            diff.append({"id": r["id"], "before": old and old["version"], "after": r["version"],
                         "status": r["status"], "source": r["source"]})
        for row in rows.values():
            if row["category"] == "directory_price" and row["status"] == "confirmed":
                org = rows.get(row["values"]["organization_id"])
                require(org and org["category"] == "organization" and org["region"] == row["region"]
                        and decision(org, today) == "confirmed", "invalid price owner")
        require(len(rows) <= MAX_ROWS and len(encode(rows)) <= 2 * MAX_BYTES, "snapshot size")
        db.execute("UPDATE hub SET previous_version=version, previous=body, version=?,high=?,body=?",
                   (manifest["version"], manifest["version"], encode(rows)))
        before_commit()  # raising here rolls back every change, including the version
        return diff


def rollback(path):
    with closing(_db(path)) as db, db:
        require(db.execute("""UPDATE hub SET version=previous_version,body=previous,
            previous_version=NULL,previous=NULL WHERE previous IS NOT NULL""").rowcount == 1, "no backup")
