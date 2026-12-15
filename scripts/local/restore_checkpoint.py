#!/usr/bin/env python3
"""Restore a DALVETER source checkpoint from a verified base ZIP and cumulative bundle.
No extraction to the filesystem, no network, no replacement of existing archives.
The manifest verifies file content, not authenticity; use a trusted base and bundle.
"""
import argparse
import hashlib
import json
import os
import re
import stat
import shutil
import tempfile
import zipfile
from pathlib import Path, PurePosixPath

MAX_FILES = 100_000
MAX_UNPACKED = 4 * 1024**3
MAX_ENTRY = 512 * 1024**2


def digest_file(path):
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def safe_name(name):
    if not isinstance(name, str) or not name.startswith("DALVETER_UNIFIED/") or len(name) > 1024:
        return False
    if any(ord(c) < 32 or ord(c) == 127 or c in '\\:<>|?*"' for c in name):
        return False
    parts = name.split('/')
    reserved = {"CON", "PRN", "AUX", "NUL", *(f"COM{i}" for i in range(1, 10)), *(f"LPT{i}" for i in range(1, 10))}
    return len(parts) <= 32 and all(
        part not in ("", ".", "..") and not part.endswith((' ', '.')) and
        len(part.encode('utf-8', errors='surrogatepass')) <= 255 and
        part.split('.', 1)[0].upper() not in reserved and
        not any(0xD800 <= ord(c) <= 0xDFFF for c in part)
        for part in parts
    )


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate manifest key")
        result[key] = value
    return result


def valid_digest(value):
    return isinstance(value, str) and re.fullmatch(r"[0-9a-f]{64}", value) is not None


def validate_tree(names):
    # Reject file/directory conflicts and case aliases before a future extraction.
    # Case-sensitive Linux ZIPs are still intended to be portable to desktop systems.
    files = set()
    directories = set()
    spellings = {}
    for name in names:
        parts = name.split('/')
        for i in range(1, len(parts) + 1):
            path = '/'.join(parts[:i])
            key = path.casefold()
            if key in spellings and spellings[key] != path:
                raise ValueError("Case-insensitive source path collision")
            spellings[key] = path
            (files if i == len(parts) else directories).add(key)
    if files & directories:
        raise ValueError("Source file/directory collision")


def index_archive(z):
    entries = z.infolist()
    if len(entries) > MAX_FILES or sum(i.file_size for i in entries) > MAX_UNPACKED:
        raise ValueError("Archive limits exceeded")
    if any(not safe_name(i.filename) or i.is_dir() or i.file_size > MAX_ENTRY for i in entries):
        raise ValueError("Invalid source entry")
    if any(i.flag_bits & 1 or (i.create_system == 3 and stat.S_IFMT(i.external_attr >> 16) not in (0, stat.S_IFREG)) for i in entries):
        raise ValueError("Encrypted or non-regular source entry")
    index = {i.filename: i for i in entries}
    if len(index) != len(entries):
        raise ValueError("Duplicate archive entry")
    if any(i.orig_filename != i.filename for i in entries):
        raise ValueError("Truncated archive entry name")
    validate_tree(index)
    return index


def restore(base, bundle, output):
    base, bundle, output = map(Path, (base, bundle, output))
    if output.exists():
        raise FileExistsError(output)
    with open(base, "rb") as base_file, zipfile.ZipFile(bundle) as pack:
        names = pack.namelist()
        if len(names) > MAX_FILES or len(names) != len(set(names)):
            raise ValueError("Duplicate bundle entry")
        mi = pack.getinfo("RESTORE_MANIFEST.json")
        di = pack.getinfo("CUMULATIVE_DELTA.zip")
        if mi.file_size > 32*1024**2 or di.file_size > MAX_ENTRY:
            raise ValueError("Bundle limits exceeded")
        m = json.loads(pack.read(mi), object_pairs_hook=unique_object)
        if not isinstance(m, dict):
            raise ValueError("Invalid manifest object")
        if m.get("format") != "dalveter-cumulative-v1":
            raise ValueError("Unsupported manifest")
        if any(not valid_digest(m.get(key)) for key in ("base_sha256", "delta_sha256", "target_sha256")):
            raise ValueError("Invalid manifest SHA-256")
        if hashlib.file_digest(base_file, "sha256").hexdigest() != m["base_sha256"]:
            raise ValueError("Base SHA-256 mismatch")
        base_file.seek(0)
        # A file-backed staging area keeps large delta bytes out of RAM.
        with tempfile.TemporaryFile() as delta_file:
            with pack.open(di) as inp:
                shutil.copyfileobj(inp, delta_file, 1024*1024)
            delta_file.seek(0)
            if hashlib.file_digest(delta_file, "sha256").hexdigest() != m["delta_sha256"]:
                raise ValueError("Delta SHA-256 mismatch")
            delta_file.seek(0)
            with zipfile.ZipFile(base_file) as original, zipfile.ZipFile(delta_file) as delta:
                before, changes = index_archive(original), index_archive(delta)
                expected = m["files"]
                if not isinstance(expected, dict) or len(expected) > MAX_FILES or any(not safe_name(n) or not valid_digest(h) for n, h in expected.items()):
                    raise ValueError("Invalid target manifest")
                validate_tree(expected)
                removed = m["removed"]
                if not isinstance(removed, list) or any(not safe_name(n) for n in removed) or len(set(removed)) != len(removed) or not set(removed) <= set(before) or set(removed) & set(changes):
                    raise ValueError("Invalid removal list")
                if (set(before) | set(changes)) - set(removed) != set(expected):
                    raise ValueError("Target file list mismatch")
                if sum((changes.get(n) or before[n]).file_size for n in expected) > MAX_UNPACKED:
                    raise ValueError("Target archive limits exceeded")
                # Build in destination directory; publish using exclusive hard link, never replace.
                fd, temp = tempfile.mkstemp(prefix=".dalveter-restore-", suffix=".zip", dir=output.parent)
                os.close(fd)
                try:
                    with zipfile.ZipFile(temp, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as result:
                        for n in sorted(expected):
                            origin = delta if n in changes else original
                            info = origin.getinfo(n)
                            hasher = hashlib.sha256()
                            zi = zipfile.ZipInfo(n, info.date_time)
                            zi.external_attr = info.external_attr
                            zi.create_system = info.create_system
                            zi.compress_type = zipfile.ZIP_DEFLATED
                            zi._compresslevel = 6
                            with origin.open(info) as inp, result.open(zi, "w") as out:
                                while chunk := inp.read(1024*1024):
                                    hasher.update(chunk)
                                    out.write(chunk)
                            if hasher.hexdigest() != expected[n]:
                                raise ValueError(f"Content SHA-256 mismatch: {n}")
                    with zipfile.ZipFile(temp) as checked:
                        if checked.testzip() is not None or set(index_archive(checked)) != set(expected):
                            raise ValueError("Output ZIP failed verification")
                    archive_sha = digest_file(temp)
                    base_file.seek(0)
                    if hashlib.file_digest(base_file, "sha256").hexdigest() != m["base_sha256"]:
                        raise ValueError("Base changed during restore")
                    os.link(temp, output)  # Atomic no-overwrite publication on the local filesystem.
                finally:
                    Path(temp).unlink(missing_ok=True)
    return {"files": len(expected), "archive_sha256": archive_sha,
            "matches_original_zip": archive_sha == m["target_sha256"], "content_verified": True}


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("base", type=Path)
    p.add_argument("bundle", type=Path)
    p.add_argument("output", type=Path)
    args = p.parse_args()
    print(json.dumps(restore(args.base, args.bundle, args.output), ensure_ascii=False))
