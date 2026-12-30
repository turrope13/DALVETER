"""Read-only local audit. Report counts and review gaps without exporting the records."""
import argparse
import collections
import json
from contextlib import closing
from datetime import date
from pathlib import Path
import sqlite3

from .model import REGIONS, FIELDS, decision, require


def summarize(path, region, day):
    require(region in REGIONS and date.fromisoformat(day).isoformat() == day, "bad context")
    with closing(sqlite3.connect(path.resolve().as_uri() + "?mode=ro", uri=True)) as db:
        db.execute("BEGIN")
        last = db.execute("SELECT digest,day,snapshot FROM reviews WHERE region=? ORDER BY seq DESC LIMIT 1",
                          (region,)).fetchone()
        actions = collections.Counter()
        open_batches = {}
        if db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='audit'").fetchone():
            for digest, action, detail in db.execute(
                    "SELECT digest,action,detail FROM audit WHERE region=? ORDER BY seq", (region,)):
                actions[action] += 1
                if action in ("accepted", "rejected"):
                    open_batches.pop(digest, None)
                    if action == "accepted":
                        open_batches.clear()  # a new snapshot invalidates earlier review receipts
                else:
                    info = json.loads(detail)
                    if info["queue"] or info["coverage"]["blocked"]:
                        open_batches[digest] = dict(state=action, ids=info["queue"],
                                                    blocked=info["coverage"]["blocked"])
    counts = collections.defaultdict(collections.Counter)
    snapshot = json.loads(last[2]) if last else {}
    for row in snapshot.values():
        state = decision(row, day)
        if state == "confirmed" and row["category"] == "directory_price":
            owner = snapshot.get(row["values"]["organization_id"])
            if not owner or decision(owner, day) != "confirmed":
                state = "unavailable"
        counts[row["category"]][state] += 1
    return dict(region=region, evaluated_on=day, last_accepted=last and last[1],
                baseline=last and last[0], inventory=counts, missing_categories=sorted(set(FIELDS)-set(counts)),
                actions=actions, pending=open_batches, legal_coverage="unknown", redistribution="HOLD")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("path", type=Path)
    cli.add_argument("--region", required=True)
    cli.add_argument("--day", required=True)
    print(json.dumps(summarize(**vars(cli.parse_args())), ensure_ascii=False, indent=2))
