"""One offline scan of a local inbox. Repeat via an operator's task scheduler."""
import argparse
import csv
import json
from pathlib import Path
from .collector import collect
from .packages import MAX_BYTES


def scan(inbox, store):
    with Path(__file__).with_name("sources").joinpath("registry.csv").open(encoding="utf-8") as file:
        for row in csv.DictReader(file):
            key = row["id"]
            candidates = [inbox / f"{key}.{fmt}" for fmt in ("csv", "json", "html", "xml", "pdf")]
            files = [p for p in candidates if p.is_file() and not p.is_symlink()]
            if len(files) != 1:
                yield {"source_id": key, "status": "ambiguous" if files else "no_local_file"}
                continue
            path = files[0]
            try:
                with path.open("rb") as stream:
                    yield collect(store, key, row["url"], path.suffix[1:], stream.read(MAX_BYTES + 1))
            except OSError:
                yield {"source_id": key, "status": "unavailable"}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inbox", type=Path)
    parser.add_argument("store", type=Path)
    args = parser.parse_args()
    print(json.dumps(list(scan(args.inbox, args.store)), ensure_ascii=False))
