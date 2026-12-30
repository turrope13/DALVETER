"""Run from repository root with Python 3.12 and cryptography. No checkout or network."""
import hashlib
import io
import json
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile

COMMITS = {
    'D001': '70f3303c39da187fc593a68cb499ba847ecf1984',
    'D002': '060ed6ef8da2539c73cb31cafe0b4135e8c9109e',
    'D003': 'f87afa2a1cdf85f43706bf6521e5a5704277112c',
}
FIX = 'app/src/testDebug/resources/d001'
REPLAY = """
import json
from pathlib import Path
from cryptography.hazmat.primitives.serialization import load_der_public_key
from datahub.demo import run, DAY
from datahub.packages import read, verify

root = Path('output')
run(root)
public = load_der_public_key((root/'trusted-public.der').read_bytes())
for n, base in [(62,0),(63,62),(64,63)]:
    parts = read(root/str(n))
    manifest, rows = verify(parts, public, DAY)
    if manifest['version'] != n or manifest['base'] != base:
        raise ValueError(n)
    for name in ('manifest.json','payload.json'):
        fixture = Path('app/src/testDebug/resources/d001') / f'{n}-{name}'
        if parts[name] != fixture.read_bytes():
            raise ValueError(str(fixture))
"""


def check(label, sha, root):
    files = ['datahub', FIX]
    sums = {}
    if label != 'D001':
        lines = subprocess.check_output(['git', 'show', sha + ':SHA256SUMS'], text=True).splitlines()
        for line in lines:
            digest, name = line.split('  ', 1)
            if name in sums:
                raise ValueError(name)
            sums[name] = digest
        if not sums:
            raise ValueError('empty inventory')
        files = ['SHA256SUMS', *sums]
    blob = subprocess.check_output(['git', 'archive', '--format=tar', sha, '--', *files])
    with tarfile.open(fileobj=io.BytesIO(blob)) as archive:
        archive.extractall(root, filter='data')
    for name, digest in sums.items():
        if hashlib.sha256((root/name).read_bytes()).hexdigest() != digest:
            raise ValueError(name)
    subprocess.run([sys.executable, '-E', '-B', '-c', REPLAY], cwd=root, check=True)
    return dict(commit=sha, inventory='PASS' if sums else 'NOT AVAILABLE',
                sha256_checked=len(sums), ephemeral_signatures_verified=[62, 63, 64],
                android_byte_matches=6,
                fixture_sha256={p.name: hashlib.sha256(p.read_bytes()).hexdigest()
                                for p in sorted((root/FIX).glob('*.json'))})


if __name__ == '__main__':
    result = {}
    for label, sha in COMMITS.items():
        with tempfile.TemporaryDirectory() as work:
            result[label] = check(label, sha, Path(work))
    print(json.dumps(result, indent=2))
