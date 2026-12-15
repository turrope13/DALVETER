#!/usr/bin/env python3
"""Read-only bounded TAR.GZ inventory; no extraction or project execution."""
import argparse
import gzip
import hashlib
import json
import stat
import tarfile
import unicodedata
from pathlib import Path

MAX_FILES = 20000
MAX_MEMBER = 128 * 1024**2
MAX_TOTAL = 512 * 1024**2
MAX_ARCHIVE = MAX_TOTAL + 64 * 1024**2


class LimitedReader:
    def __init__(self, source):
        self.source = source
        self.remaining = MAX_ARCHIVE
    def read(self, size):
        if size < 0 or size > self.remaining:
            raise ValueError('decompressed stream limit')
        data = self.source.read(size)
        self.remaining -= len(data)
        return data


def audit(archive, expected_root='DALVETER_UNIFIED'):
    archive = Path(archive)
    files, seen, kinds = {}, set(), {}
    total = 0
    with archive.open('rb') as raw:
        before = archive.stat()
        if not stat.S_ISREG(before.st_mode) or before.st_size > MAX_ARCHIVE:
            raise ValueError('invalid archive size or type')
        digest = hashlib.sha256()
        for chunk in iter(lambda: raw.read(1024**2), b''):
            digest.update(chunk)
        raw.seek(0)
        with gzip.GzipFile(fileobj=raw) as gz:
            limited = LimitedReader(gz)
            with tarfile.open(fileobj=limited, mode='r|') as tar:
                for member in tar:
                    name = member.name
                    parts = name.split('/')
                    if (not name or parts[0] != expected_root or
                        any(not p or p in ('.', '..') or p.endswith((' ', '.')) or
                            any(ord(c) < 32 or ord(c) == 127 or c in '\\:<>"|?*' for c in p)
                            for p in parts)):
                        raise ValueError('unsafe path: ' + repr(name))
                    key = unicodedata.normalize('NFC', name).casefold()
                    if key in seen or len(seen) >= MAX_FILES:
                        raise ValueError('duplicate or entry limit: ' + name)
                    seen.add(key)
                    if not (member.isdir() or member.isreg()) or member.issparse():
                        raise ValueError('unsupported member: ' + name)
                    kinds[key] = member.isdir()
                    if member.isdir():
                        if member.size != 0:
                            raise ValueError('nonempty directory record')
                        continue
                    if len(parts) < 2 or member.size < 0 or member.size > MAX_MEMBER:
                        raise ValueError('invalid member size or root')
                    total += member.size
                    if total > MAX_TOTAL:
                        raise ValueError('total size limit')
                    h = hashlib.sha256()
                    count = 0
                    with tar.extractfile(member) as f:
                        for chunk in iter(lambda: f.read(1024**2), b''):
                            count += len(chunk)
                            h.update(chunk)
                    if count != member.size:
                        raise ValueError('member size mismatch')
                    files['/'.join(parts[1:])] = h.hexdigest()
            # Consume compressed stream to verify gzip CRC, including trailing bytes.
            trailing = 0
            while chunk := limited.read(1024**2):
                trailing += len(chunk)
                if trailing > 1024**2 or any(chunk):
                    raise ValueError('unexpected trailing TAR data')
        for key in kinds:
            parts = key.split('/')
            if any(kinds.get('/'.join(parts[:i])) is False for i in range(1, len(parts))):
                raise ValueError('file/directory prefix collision')
        raw.seek(0)
        after_hash = hashlib.sha256()
        for chunk in iter(lambda: raw.read(1024**2), b''):
            after_hash.update(chunk)
        after = archive.stat()
        if after_hash.digest() != digest.digest() or (before.st_dev, before.st_ino, before.st_size, before.st_mtime_ns) != (after.st_dev, after.st_ino, after.st_size, after.st_mtime_ns):
            raise ValueError('archive changed during audit')
    if not files:
        raise ValueError('empty source archive')
    return {'sha256': digest.hexdigest(), 'entries': len(seen), 'files': len(files), 'payload_bytes': total, 'manifest': dict(sorted(files.items()))}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', type=Path)
    parser.add_argument('--json', type=Path, required=True)
    args = parser.parse_args()
    try:
        report = audit(args.archive)
        with args.json.open('x', encoding='utf-8') as out:
            json.dump(report, out, ensure_ascii=True, indent=2)
            out.write('\n')
        print('TAR static audit PASS:', report['files'], 'files')
    except (OSError, EOFError, ValueError, tarfile.TarError) as exc:
        print('BLOCKED:', exc)
        return 2
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
