#!/usr/bin/env python3
"""Check vector resources without requiring the historical upstream ZIP.

The default gate verifies every resource against the committed Git-blob and
SHA-256 provenance manifest, then checks Android XML shape and Kotlin use.
Pass --archive /path/to/genuine.zip to additionally perform the historical
byte-for-byte comparison against that archive. This is not AAPT2 validation.
"""
import argparse
import hashlib
import json
import re
import zipfile
import xml.etree.ElementTree as ET
from contextlib import nullcontext
from pathlib import Path

root = Path(__file__).resolve().parents[2]
main = root / 'app/src/main'
ns = '{http://schemas.android.com/apk/res/android}'


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def git_blob_sha1(payload):
    header = f'blob {len(payload)}\0'.encode('ascii')
    return hashlib.sha1(header + payload).hexdigest()


parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--archive', type=Path,
                    help='optional genuine upstream ZIP for historical byte comparison')
args = parser.parse_args()

data = json.loads((root / 'RESOURCE_MANIFEST.json').read_text())
manifest = [entry for key, entries in data.items()
            if re.fullmatch(r'unified_\d+_vector_resources', key) for entry in entries]
require(len(manifest) == len({x['resource'] for x in manifest}), 'duplicate manifest resources')
provenance = json.loads((root / 'integration/upstream/integrated-vector-provenance.json').read_text())
require(re.fullmatch(r'[0-9a-f]{40}', provenance['provenance_commit']),
        'invalid provenance commit')
provenance_rows = provenance['resources']
require(len(provenance_rows) == len({x['resource'] for x in provenance_rows}),
        'duplicate provenance resources')
require({x['resource'] for x in manifest} == {x['resource'] for x in provenance_rows},
        'manifest and provenance resource sets differ')
provenance_by_name = {x['resource']: x for x in provenance_rows}
source = '\n'.join(p.read_text() for p in (main / 'java').rglob('*.kt'))
archive_path = args.archive if args.archive is None or args.archive.is_absolute() else root / args.archive
archive_context = zipfile.ZipFile(archive_path) if archive_path is not None else nullcontext(None)

with archive_context as archive:
    names = archive.namelist() if archive is not None else []
    for entry in manifest:
        name = entry['resource']
        expected = provenance_by_name[name]
        require(entry['source'] == expected['source'], f'source mapping changed: {name}')
        require(expected['path'] == f'app/src/main/res/drawable/{name}', f'path changed: {name}')
        p = main / 'res/drawable' / name
        require(p.is_file(), f'missing resource: {name}')
        payload = p.read_bytes()
        require(hashlib.sha256(payload).hexdigest() == expected['sha256'],
                f'SHA-256 mismatch: {name}')
        require(git_blob_sha1(payload) == expected['git_blob'], f'Git blob mismatch: {name}')
        require(re.search(r'\bR\.drawable\.' + re.escape(p.stem) + r'\b', source),
                f'No source reference: {name}')
        vector = ET.fromstring(payload)
        require(vector.tag == 'vector', name)
        for attr in ['width', 'height', 'viewportWidth', 'viewportHeight']:
            require(float(vector.attrib[ns + attr].removesuffix('dp')) > 0, name)
        paths = list(vector.iter('path'))
        require(paths, name)
        require(all(el.get(ns + 'pathData') for el in paths), name)
        if archive is not None:
            candidates = [x for x in names if x == entry['source'] or x.endswith('/' + entry['source'])]
            require(len(candidates) == 1, f'archive source is not unique: {name}')
            require(payload == archive.read(candidates[0]), f'archive byte mismatch: {name}')
        print('PASS', name)

if archive is None:
    print(f'Integrated vectors: {len(manifest)} resources passed committed Git-blob/SHA-256, '
          'reference and XML checks; upstream archive NOT_RUN')
else:
    print(f'Integrated vectors: {len(manifest)} resources passed committed provenance, '
          'archive byte, reference and XML checks')
