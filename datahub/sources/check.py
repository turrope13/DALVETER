"""Offline registry tests and deterministic HomeRegionCatalog projection."""
import json
from urllib.parse import urlsplit
import csv
import datetime
import io
import re
import sys
from probe import HERE, TARGETS, FIELDS, HOURS


def regions():
    src = HERE.parents[1] / 'app/src/main/java/ru/dikora/app/data/profile/HomeRegionCatalog.kt'
    block = src.read_text(encoding='utf8').split('private val rows = """')[1].split('"""')[0]
    rows = [line.strip().split('|') for line in block.strip().splitlines()]
    assert len(rows) == len(dict(rows)) == 89, 'Review changed region list'
    assert all(name and re.fullmatch('(RU|APP)-[A-Z]+', key) for key, name in rows)
    return rows


def organizations(areas):
    # Project only public web references, never copy the contact list.
    path = HERE.parents[1] / "app/src/main/assets/release_v1/hunting_grounds.json"
    by_name = {v: k for k, v in areas}
    out = io.StringIO()
    writer = csv.writer(out, lineterminator="\n")
    writer.writerow("id,type,scope,url,asset_checked,format,cadence,terms,stable_api,adapter,proposed_hours".split(","))
    links = {}
    for entry in json.loads(path.read_text(encoding="utf-8"))["entries"]:
        region = by_name[entry["region"]]
        key = "org-" + entry["id"]
        parts = urlsplit(entry["website"])
        assert parts.scheme == "https" and parts.hostname and not (parts.username or parts.query or parts.fragment)
        datetime.date.fromisoformat(entry["checkedAt"])
        links.setdefault(region, []).append(key)
        writer.writerow([key, "organization|price", region, entry["website"], entry["checkedAt"],
                         "unknown", "unknown", "manual_link_only", "unconfirmed", "editorial.organization", 168])
    return links, out.getvalue()


def matrix():
    areas = regions()
    sites, urls = organizations(areas)
    stream = io.StringIO()
    out = csv.writer(stream, lineterminator='\n')
    out.writerow(['id', 'name', 'federal_links', 'regional_candidates', 'business_links', 'legal_coverage'])
    with (HERE / 'registry.csv').open(encoding='utf8') as file:
        reader = csv.DictReader(file)
        assert reader.fieldnames == FIELDS
        records = list(reader)
    assert [r['id'] for r in records] == list(TARGETS)
    for row in records:
        key = row['id']
        assert tuple(row[k] for k in ('type', 'scope', 'url')) == TARGETS[key]
        assert row['scope'] == '*' or row['scope'] in dict(areas)
        assert all(row.values()) and None not in row
        assert int(row['proposed_hours']) == HOURS[key]
        assert row['adapter'] == 'editorial.' + key
        assert row['terms'] == 'manual_link_only' and row['stable_api'] == 'unconfirmed'
        assert re.fullmatch('HTTP_[1-5][0-9]{2}|curl_[1-9][0-9]*', row['transport'])
        assert row['transport'] == 'HTTP_200' or row['format'] == 'unknown'
        datetime.date.fromisoformat(row['checked_utc'])

    def links(scope):
        return '|'.join(r['id'] for r in records if r['scope'] == scope)

    for key, name in areas:
        out.writerow([key, name, links('*'), links(key), '|'.join(sites.get(key, [])), 'unknown'])
    return stream.getvalue(), urls


if __name__ == '__main__':
    if not __debug__:
        sys.exit('Run without -O')
    expected, business = matrix()
    extra = HERE / "organizations.csv"
    path = HERE / 'regions.csv'
    if sys.argv[1:] == ['--write']:
        extra.write_bytes(business.encode())
        path.write_bytes(expected.encode())
    elif sys.argv[1:]:
        sys.exit('Usage: check.py [--write]')
    assert extra.read_bytes() == business.encode(), "Stale organization links"
    assert path.read_bytes() == expected.encode(), 'Stale region matrix'
    print(f'PASS: {len(TARGETS)} sources, {len(business.splitlines())-1} organization links, {len(regions())} regions')
