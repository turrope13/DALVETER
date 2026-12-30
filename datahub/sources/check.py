"""Offline registry tests and deterministic HomeRegionCatalog projection."""
import csv
import datetime
import io
import re
import sys
from probe import HERE, TARGETS, FIELDS


def regions():
    src = HERE.parents[1] / 'app/src/main/java/ru/dikora/app/data/profile/HomeRegionCatalog.kt'
    block = src.read_text(encoding='utf8').split('private val rows = """')[1].split('"""')[0]
    rows = [line.strip().split('|') for line in block.strip().splitlines()]
    assert len(rows) == len(dict(rows)) == 89, 'Review changed region list'
    assert all(name and re.fullmatch('(RU|APP)-[A-Z]+', key) for key, name in rows)
    return rows


def matrix():
    areas = regions()
    stream = io.StringIO()
    out = csv.writer(stream, lineterminator='\n')
    out.writerow(['id', 'name', 'federal_links', 'regional_candidates', 'legal_coverage'])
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
        assert row['adapter'] == 'editorial.' + key
        assert row['terms'] == 'manual_link_only' and row['stable_api'] == 'unconfirmed'
        assert re.fullmatch('HTTP_[1-5][0-9]{2}|curl_[1-9][0-9]*', row['transport'])
        assert row['transport'] == 'HTTP_200' or row['format'] == 'unknown'
        datetime.date.fromisoformat(row['checked_utc'])

    def links(scope):
        return '|'.join(r['id'] for r in records if r['scope'] == scope)

    for key, name in areas:
        out.writerow([key, name, links('*'), links(key), 'unknown'])
    return stream.getvalue()


if __name__ == '__main__':
    if not __debug__:
        sys.exit('Run without -O')
    expected = matrix()
    path = HERE / 'regions.csv'
    if sys.argv[1:] == ['--write']:
        path.write_bytes(expected.encode())
    elif sys.argv[1:]:
        sys.exit('Usage: check.py [--write]')
    assert path.read_bytes() == expected.encode(), 'Stale region matrix'
    print(f'PASS: {len(TARGETS)} sources, {len(regions())} regions')
