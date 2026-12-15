#!/usr/bin/env python3
"""Verify provisioned build inputs; no downloading, writes, or license acceptance."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import sys

ROOT = Path(__file__).resolve().parent


def verify(directory, entries, algorithm):
    """Return all missing/invalid files. The caller must stop on any error."""
    errors = []
    if not directory.is_dir():
        return [f"Input directory missing: {directory}"]
    for name, digest in entries.items():
        path = PurePosixPath(name)
        if (path.is_absolute() or '..' in path.parts or not path.parts
                or str(path) != name or '\\' in name):
            errors.append(f"Invalid lock path: {name}")
            continue
        if not isinstance(digest, str) or not re.fullmatch(
            f'[0-9a-f]{{{hashlib.new(algorithm).digest_size * 2}}}', digest
        ):
            errors.append(f"Invalid lock digest: {name}")
            continue
        file = directory / name
        try:
            if not file.is_file():
                errors.append(f"Missing: {name}")
                continue
            with file.open('rb') as stream:
                actual = hashlib.file_digest(stream, algorithm).hexdigest()
            if actual != digest:
                errors.append(f"Hash mismatch: {name}")
        except OSError as exc:
            errors.append(f"Unreadable: {name}: {exc.strerror}")
    if not entries:
        errors.append('Empty input lock')
    return errors


def lock(mode):
    if mode == 'tools':
        return {name: entry['sha256'] for name, entry in json.loads(
            (ROOT / 'tools.json').read_text()).items()}, 'sha256'
    return json.loads((ROOT / 'robolectric-lock.json').read_text()), 'sha512'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['tools', 'robolectric'])
    parser.add_argument('directory', type=Path)
    args = parser.parse_args()
    entries, algorithm = lock(args.mode)
    errors = verify(args.directory, entries, algorithm)
    print(json.dumps({'mode': args.mode, 'expected': len(entries),
                      'verified': not errors, 'errors': errors}, ensure_ascii=False))
    return 2 if errors else 0


if __name__ == '__main__':
    sys.exit(main())
