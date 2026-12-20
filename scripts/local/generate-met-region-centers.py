#!/usr/bin/env python3
"""Regenerate the public-center Kotlin rows using a locally provided pinned Natural Earth extract."""
import collections
from decimal import Decimal, ROUND_DOWN
import hashlib
import json
from pathlib import Path
import re
import sys
EXPECTED_SHA = "9b8e3de09048ef00dfc70357dbb9fa324493f214b5e0ae4daf1aa79a8d10116b"
p = Path(sys.argv[1])
raw = p.read_bytes()
assert hashlib.sha256(raw).hexdigest() == EXPECTED_SHA, "wrong upstream snapshot"
features = json.loads(raw, parse_float=Decimal)["features"]
cities = collections.defaultdict(list)
for feature in features:
    prop = feature["properties"]
    if prop["ADM0_A3"] == "RUS" and prop["FEATURECLA"] in {"Admin-0 capital", "Admin-1 capital", "Populated place"}:
        cities[prop["NAME"]].append(feature)
def kotlin_string(value):
    return json.dumps(value, ensure_ascii=False).replace("$", "\\$")
def coordinate(value, bound):
    v = Decimal(value)
    assert v.is_finite() and -bound <= v <= bound and v != 0
    return str(v.quantize(Decimal("0.0001"), rounding=ROUND_DOWN))
rows = []
codes = set()
for line in Path(__file__).with_name("met-region-center-source.txt").read_text().splitlines():
    r, name, *region = line.split("|")
    assert re.fullmatch(r"RU-[A-Z]{2,3}", r) and r not in codes, r
    codes.add(r)
    matches = [f for f in cities[name] if not region or f["properties"]["ADM1NAME"] == region[0]]
    assert len(matches) == 1, (r, name, len(matches))
    city = matches[0]
    prop = city["properties"]
    label = prop["NAME_RU"]
    assert isinstance(label, str) and re.search("[А-Яа-яЁё]", label) and not any(ord(c)<32 for c in label), label
    assert city["geometry"]["type"] == "Point"
    lon, lat = city["geometry"]["coordinates"]
    rows.append(f"        {kotlin_string(r)} to Center({kotlin_string(r)}, {kotlin_string(label)}, {coordinate(lat, 90)}, {coordinate(lon, 180)}), // NE {prop['NE_ID']}")
assert len(rows) == 83
print("\n".join(sorted(rows)))
