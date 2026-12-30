"""Offline cross-category replay from fixed lab-only observations and review receipts."""
import argparse
import json
from pathlib import Path
from cryptography.hazmat.primitives.asymmetric import ec

from .demo import DAY, URL
from .model import require
from .packages import SIGN, apply, build, current, encode, read
from .pilot import history, process

REGION = "RU-PRI"
FIXTURES = Path(__file__).with_name("examples") / "d004"


def documents():
    rows = []
    for item in json.loads((FIXTURES / "cards.json").read_bytes()):
        values = item["values"]
        rows.append(dict(schema=1, id=item["id"], category=item["category"], region=REGION,
                         scope="Учебная зона D004", source=URL, document="D004 synthetic · " + item["id"],
                         version=1, published="2026-01-10", detected="2026-01-12", checked=DAY,
                         effective=DAY, ends=None, fresh_until="2027-01-15", values=values,
                         origin={k: dict(url=URL, point="lab." + k) for k in values}))
    yield rows
    # The archive retains the same ID. Only a separate, fixed editorial receipt can cancel.
    changes = {"lab-fish": {"title": "Учебная рыба · исправлено"},
               "lab-guide": {}, "lab-price": {"amount": "2.00"}}
    yield [dict(row, version=2, values={**row["values"], **changes[row["id"]]})
           if row["id"] in changes else row for row in rows]


def run(root):
    root.mkdir(parents=True, exist_ok=False)
    desk, store = root / "desk.sqlite", root / "delivery.sqlite"
    key = ec.generate_private_key(ec.SECP256R1())
    results = []
    for n, rows in enumerate(documents(), 1):
        document = root / f"{n}.json"
        document.write_bytes(encode(rows))
        args = (desk, document, REGION, DAY)
        report = process(*args)
        if n == 2:
            process(*args, disposition="deferred", reason="second_review", expected_digest=report["digest"])
        result = process(*args, approvals=FIXTURES / f"{n}.review.json")
        changes = result["changes"]
        packet = build(changes, n, n-1, DAY, lambda data: key.sign(data, SIGN))
        folder = root / str(n)
        folder.mkdir()
        for name, payload in packet.items():
            (folder / name).write_bytes(payload)
        diff = apply(store, read(folder), key.public_key(), DAY)
        version, delivered = current(store)
        require(version == n and len(delivered) == len(rows), "delivery mismatch")
        results.append(dict(version=n, bytes=sum(map(len, packet.values())), diff=diff,
                            coverage=report["coverage"], count=len(delivered)))
    return dict(synthetic=True, external_publication=False, batches=results, history=history(desk, REGION))


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("out", type=Path)
    print(json.dumps(run(cli.parse_args().out), ensure_ascii=False, indent=2))
