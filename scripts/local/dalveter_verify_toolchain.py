#!/usr/bin/env python3
"""Verify four local DALVETER archives; optionally install an isolated Linux x86_64 layout.
Requires Python 3.11 or later.

Pins are from scripts/local/dalveter-linux-x64-toolchain.lock.json at
af9e4eb650a12879c7dda7dfaa5343398042982d. No network, subprocesses, cache
writes, SDK license acceptance, dependency resolution, tests or APK builds.
Verify-only may use unlinked temporary files; it never creates an install directory.
"""
import argparse
import ctypes
import errno
import hashlib
import os
import posixpath
import secrets
import shutil
import stat
import sys
import tarfile
import tempfile
import zipfile
from contextlib import contextmanager, nullcontext
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Archive:
    name: str
    size: int
    sha: str
    kind: str
    root: str
    destination: str
    entrypoints: tuple


ARCHIVES = (
    Archive("zulu17.70.201-ca-jdk17.0.21.1-linux_x64.tar.gz", 198623362,
            "2837aee74267e02106ee6006809bb0de23ccfa43bf5005621517194b79975695",
            "tar", "zulu*", "jdk-17", ("bin/java", "bin/javac")),
    Archive("gradle-8.9-bin.zip", 136114148,
            "d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab",
            "zip", "gradle-8.9", "gradle-8.9", ("bin/gradle",)),
    Archive("platform-35_r02.zip", 64273788,
            "0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0",
            "zip", "android-35", "android-sdk/platforms/android-35", ("android.jar",)),
    Archive("build-tools_r34-linux.zip", 61224257,
            "e858c4b60069d0431051b225d384413b1643e1289b00a4825aed347f25bd510f",
            "zip", "android-14", "android-sdk/build-tools/34.0.0", ("aapt2",)),
)
MAX_MEMBERS = 100_000
MAX_EXPANDED = 3 * 1024 ** 3
MAX_LINK = 4096


@dataclass(frozen=True)
class Node:
    kind: str
    member: object
    size: int
    mode: int
    target: str = ""


def fail(message):
    raise ValueError(message)


def components(name):
    if (not name or name.startswith("/") or "\\" in name or ":" in name or
            not name.isprintable() or len(name.encode("utf-8")) > MAX_LINK):
        fail("unsafe archive path or link")
    parts = tuple(name.split("/"))
    if "" in parts or any(len(p.encode("utf-8")) > 255 for p in parts):
        fail("empty or oversized archive path component")
    return parts


def member_path(name):
    parts = components(name[:-1] if name.endswith("/") else name)
    if any(p in (".", "..") for p in parts):
        fail("dot or traversal archive entry")
    return parts


@contextmanager
def checked_snapshot(path, spec):
    flags = os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK | os.O_CLOEXEC
    with os.fdopen(os.open(path, flags), "rb") as source, tempfile.TemporaryFile(dir="/tmp") as sealed:
        info = os.fstat(source.fileno())
        if not stat.S_ISREG(info.st_mode) or info.st_size != spec.size:
            fail("input is not a regular file of the pinned size")
        digest, left = hashlib.sha256(), spec.size
        while left:
            buf = source.read(min(left, 1024 * 1024))
            if not buf:
                fail("input ended before the pinned size")
            left -= len(buf)
            digest.update(buf)
            sealed.write(buf)
        if source.read(1) or digest.hexdigest() != spec.sha:
            fail("input length or SHA-256 differs from the pin")
        sealed.seek(0)
        yield sealed


def tar_nodes(archive):
    for entry in archive:
        if entry.isdir():
            kind = "dir"
        elif entry.isfile() and not entry.issparse():
            kind = "file"
        elif entry.issym():
            kind = "link"
        else:
            fail("unsupported tar entry: hard links, sparse and special files are not allowed")
        yield entry.name, Node(kind, entry, entry.size, entry.mode, entry.linkname)


def zip_nodes(archive):
    for entry in archive.infolist():
        mode = (entry.external_attr >> 16) if entry.create_system == 3 else 0
        typ = stat.S_IFMT(mode)
        target = ""
        if typ == stat.S_IFLNK and not entry.is_dir():
            if not (0 < entry.file_size <= MAX_LINK):
                fail("oversized or empty zip symlink")
            with archive.open(entry) as stream:
                target = stream.read(MAX_LINK + 1).decode("utf-8")
            kind = "link"
        elif entry.is_dir() and typ in (0, stat.S_IFDIR):
            kind = "dir"
        elif not entry.is_dir() and typ in (0, stat.S_IFREG):
            kind = "file"
        else:
            fail("unsupported zip entry type")
        yield entry.orig_filename, Node(kind, entry, entry.file_size, mode, target)


def link_path(path, value, dirs):
    parts = list(path[:-1])
    literal = components(value)
    for i, part in enumerate(literal):
        if part == "..":
            if not parts:
                fail("symlink leaves archive root")
            parts.pop()
        elif part != ".":
            parts.append(part)
        if parts and i + 1 != len(literal) and tuple(parts) not in dirs:
            fail("symlink target traverses a non-directory")
    return tuple(parts)


def plan(records, spec):
    nodes, dirs, links, top, root_seen, total = {}, set(), {}, None, False, 0
    for i, (name, node) in enumerate(records, 1):
        if i > MAX_MEMBERS:
            fail("too many archive entries")
        path = member_path(name)
        if top is None:
            top = path[0]
            if ((spec.root.endswith("*") and not top.startswith(spec.root[:-1])) or
                    (not spec.root.endswith("*") and top != spec.root)):
                fail("unexpected top-level archive directory")
        if path[0] != top:
            fail("multiple top-level archive directories")
        key = path[1:]
        if not key:
            if node.kind != "dir" or root_seen:
                fail("invalid or duplicate top-level archive entry")
            root_seen = True
            continue
        if key in nodes:
            fail("duplicate archive member")
        if node.kind == "file":
            total += node.size
            if node.size < 0 or total > MAX_EXPANDED:
                fail("expanded archive size exceeds the limit")
        nodes[key] = node
        dirs.update(key[:i] for i in range(1, len(key)))
        if node.kind == "dir":
            dirs.add(key)
    if not nodes:
        fail("empty archive")
    if any(k in nodes and nodes[k].kind != "dir" for k in dirs):
        fail("member would traverse a file or symlink")
    for path, node in nodes.items():
        if node.kind == "link":
            target = link_path(path, node.target, dirs)
            if target not in dirs and target not in nodes:
                fail("dangling or root alias symlink")
            links[path] = target

    def terminal(path):
        seen = set()
        while path in links:
            if path in seen:
                fail("cyclic archive symlink")
            seen.add(path)
            path = links[path]
        return path

    for path in links:
        target = terminal(path)
        if target in dirs and path[:len(target)] == target:
            fail("symlink points to its own ancestor directory")
    for entry in spec.entrypoints:
        item = nodes.get(terminal(tuple(entry.split("/"))))
        if item is None or item.kind != "file" or not item.size:
            fail("missing or empty expected entrypoint")
    return nodes, dirs, links


def unpack(snapshot, spec, destination):
    with (tarfile.open(fileobj=snapshot, mode="r:gz") if spec.kind == "tar"
          else zipfile.ZipFile(snapshot)) as archive:
        opener = archive.extractfile if spec.kind == "tar" else archive.open
        records = tar_nodes(archive) if spec.kind == "tar" else zip_nodes(archive)
        nodes, dirs, links = plan(records, spec)
        if destination is None:
            return len(nodes), len(links)
        destination.mkdir(parents=True, exist_ok=False)
        for key in sorted(dirs, key=lambda p: (len(p), p)):
            destination.joinpath(*key).mkdir()
        for key, node in nodes.items():
            if node.kind != "file":
                continue
            path = destination.joinpath(*key)
            size = 0
            with opener(node.member) as source, path.open("xb") as out:
                while buf := source.read(1024 * 1024):
                    size += len(buf)
                    if size > node.size:
                        fail("payload exceeds archive metadata")
                    out.write(buf)
            if size != node.size:
                fail("payload size differs from archive metadata")
            # Normalize archive permissions; restore execute bits but never
            # ownership, setuid/setgid or arbitrary write permissions.
            executable = node.mode & 0o111
            if "/".join(key) in spec.entrypoints and key[-1] != "android.jar":
                executable |= 0o111
            path.chmod(0o644 | executable)
        for key, target in links.items():
            parent = "/".join(key[:-1]) or "."
            rel = posixpath.relpath("/".join(target), parent)
            destination.joinpath(*key).symlink_to(rel)
        for entry in spec.entrypoints:
            path = destination.joinpath(*entry.split("/"))
            if not path.is_file() or (entry != "android.jar" and not path.stat().st_mode & 0o111):
                fail("installed entrypoint is not usable as a file")
        return len(nodes), len(links)


def publish_noreplace(parent, stage, target):
    libc = ctypes.CDLL(None, use_errno=True)
    rename = getattr(libc, "renameat2", None)
    if rename is None:
        fail("Linux renameat2 unavailable; refusing non-atomic install")
    rename.argtypes = (ctypes.c_int, ctypes.c_char_p, ctypes.c_int,
                       ctypes.c_char_p, ctypes.c_uint)
    rename.restype = ctypes.c_int
    if rename(parent, os.fsencode(stage), parent, os.fsencode(target), 1) != 0:
        code = ctypes.get_errno()
        raise OSError(code, os.strerror(code), target)


def require_isolated_parent(parent):
    configured = ("JAVA_HOME", "GRADLE_HOME", "GRADLE_USER_HOME", "ANDROID_HOME", "ANDROID_SDK_ROOT")
    protected = [Path(os.environ[k]).resolve() for k in configured if os.environ.get(k)]
    home = Path.home()
    protected.extend(p.resolve() for p in (home / ".gradle", home / "Android/Sdk"))
    if any(parent.is_relative_to(path) for path in protected):
        fail("install destination is inside an existing tool or cache directory")
    for ancestor in (parent, *parent.parents):
        if ((ancestor / "bin/gradle").is_file() or
                ((ancestor / "release").is_file() and (ancestor / "bin/java").is_file()) or
                ((ancestor / "platforms").is_dir() and (ancestor / "build-tools").is_dir())):
            fail("install destination is inside an existing tool layout")


@contextmanager
def fresh_install(target):
    if target.name in ("", ".", ".."):
        fail("install destination must be a new named directory")
    fd = os.open(target.parent, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW | os.O_CLOEXEC)
    name = None
    committed = False
    try:
        metadata = os.fstat(fd)
        if (metadata.st_uid not in (0, os.geteuid()) or
                (metadata.st_mode & 0o022 and not metadata.st_mode & stat.S_ISVTX)):
            fail("unsafe install parent ownership or write permissions")
        require_isolated_parent(Path(f"/proc/self/fd/{fd}").resolve(strict=True))
        try:
            os.stat(target.name, dir_fd=fd, follow_symlinks=False)
        except FileNotFoundError:
            pass
        else:
            raise FileExistsError(errno.EEXIST, "destination already exists", target)
        proposed = ".dalveter-stage-" + secrets.token_hex(16)
        os.mkdir(proposed, mode=0o700, dir_fd=fd)
        name = proposed
        stage = Path(f"/proc/self/fd/{fd}") / name
        yield stage
        publish_noreplace(fd, name, target.name)
        committed = True
    finally:
        try:
            if name is not None and not committed:
                shutil.rmtree(name, dir_fd=fd)
        finally:
            os.close(fd)


def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--archives", type=Path, required=True, metavar="LOCAL_DIRECTORY")
    operation = cli.add_mutually_exclusive_group(required=True)
    operation.add_argument("--verify-only", action="store_true")
    operation.add_argument("--install", type=Path, metavar="NEW_DIRECTORY")
    args = cli.parse_args(argv)
    current = "bootstrap"
    try:
        if sys.version_info < (3, 11):
            fail("Python 3.11 or later is required")
        host = os.uname()
        if (host.sysname, host.machine) != ("Linux", "x86_64"):
            fail("only Linux x86_64 is supported")
        with (fresh_install(args.install) if args.install is not None else nullcontext(None)) as stage:
            for spec in ARCHIVES:
                current = spec.name
                with checked_snapshot(args.archives / spec.name, spec) as snapshot:
                    count, links = unpack(snapshot, spec, stage / spec.destination if stage else None)
                print(f"VERIFIED {spec.name} bytes={spec.size} entries={count} symlinks={links}")
            current = "atomic_publish"
        print("PASS " + ("isolated install" if args.install is not None else "verify-only")
              + " 4/4; AGP, Robolectric, tests and packaging NOT RUN")
        return 0
    except (OSError, ValueError, EOFError, tarfile.TarError, zipfile.BadZipFile, RuntimeError) as error:
        print(f"STOP {current}: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
