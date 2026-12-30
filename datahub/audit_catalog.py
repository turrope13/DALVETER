"""Offline preflight for a local DALVETER catalog. Only aggregate counts leave the process."""
import argparse
import json
from hashlib import sha256
from pathlib import Path
from .model import require
from .pilot import read_local

HERE = Path(__file__).parent
BUNDLED = HERE.parent / "app/src/main/assets/knowledge/catalog-v1.json"


def audit(path):
    raw, catalog = read_local(path)
    revision = catalog["revision"]
    articles = catalog["articles"]
    require(type(revision) is int and revision > 0 and isinstance(articles, list) and articles, "catalog")
    ids = {row["id"] for row in articles}
    require(len(ids) == len(articles) and all(isinstance(k, str) and k.strip() for k in ids), "article IDs")
    incoming = {item["id"] for n in (62, 63, 64)
                for item in read_local(HERE / "examples" / f"{n}.json")[1]}
    collisions = len(ids.intersection(incoming))
    return dict(revision=revision, articles=len(ids), sha256=sha256(raw).hexdigest(),
                id_collisions=collisions, pilot_preflight=not collisions and revision < 62)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("catalog", nargs="?", type=Path, default=BUNDLED)
    result = audit(parser.parse_args().catalog)
    print(json.dumps(result))
    if not result["pilot_preflight"]:
        raise SystemExit("Rebase the pilot and review identity mappings first")
