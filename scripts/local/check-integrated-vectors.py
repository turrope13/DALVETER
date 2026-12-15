#!/usr/bin/env python3
"""Check imported vector bytes, Android XML shape and resource use. Not AAPT2 validation."""
import json, re, zipfile, xml.etree.ElementTree as ET
from pathlib import Path
root = Path(__file__).resolve().parents[2]
main = root/'app/src/main'
ns = '{http://schemas.android.com/apk/res/android}'
data = json.loads((root/'RESOURCE_MANIFEST.json').read_text())
manifest = [entry for key, entries in data.items() if re.fullmatch(r'unified_\d+_vector_resources', key) for entry in entries]
assert len(manifest) == len({x['resource'] for x in manifest})
source = '\n'.join(p.read_text() for p in (main/'java').rglob('*.kt'))
with zipfile.ZipFile(root/'integration/upstream/DALVETER_ASSETS_FINAL.zip') as archive:
    names = archive.namelist()
    for entry in manifest:
        name = entry['resource']; p = main/'res/drawable'/name
        candidates = [x for x in names if x == entry['source'] or x.endswith('/'+entry['source'])]
        assert len(candidates) == 1, entry
        assert p.read_bytes() == archive.read(candidates[0]), name
        assert re.search(r'\bR\.drawable\.'+re.escape(p.stem)+r'\b', source), f'No source reference: {name}'
        vector = ET.parse(p).getroot()
        assert vector.tag == 'vector', name
        for attr in ['width','height','viewportWidth','viewportHeight']:
            assert float(vector.attrib[ns+attr].removesuffix('dp')) > 0, name
        assert all(el.get(ns+'pathData') for el in vector.iter('path')), name
        assert list(vector.iter('path')), name
        print('PASS', name)
print(f'Integrated vectors: {len(manifest)} resources passed byte, reference and XML checks')
