#!/usr/bin/env python3
"""Verify or explicitly download four DALVETER archives; optionally install an isolated Linux x86_64 layout.
Requires Python 3.11 or later.

Pins are from scripts/local/dalveter-linux-x64-toolchain.lock.json at
af9e4eb650a12879c7dda7dfaa5343398042982d. Verify/install stay offline.
Only --download uses the network and requires an existing --archives directory.
It checks transport pins without unpacking or installing. HTTPS follows a configured
credential-free HTTP CONNECT route; pinned hosts cannot bypass it via NO_PROXY.
No subprocesses, cache writes, SDK license acceptance, dependency resolution, tests or APK builds.
Verify-only may use unlinked temporary files; it never creates an install directory.
"""
import argparse
import ctypes
import errno
import hashlib
import http.client
import json
import os
import posixpath
import re
import secrets
import shutil
import signal
import stat
import sys
import tarfile
import tempfile
import zipfile
from contextlib import contextmanager, nullcontext
from dataclasses import dataclass
from pathlib import Path
from urllib import error as urlerror, parse as urlparse, request as urlrequest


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



LOCK_SHA256 = "e962e86be842c0035ddf3b0176343709ff884298330d836cb5e9c3619187b562"
DOWNLOAD_SECONDS = 240
SOCKET_TIMEOUT = 20
MAX_REDIRECTS = 4


@dataclass(frozen=True)
class ArchiveSource:
    url: str
    final_hosts: tuple
    hop_hosts: tuple


def load_archive_sources():
    path = Path(__file__).with_name("dalveter-linux-x64-toolchain.lock.json")
    with path.open("rb") as stream:
        raw = stream.read(16 * 1024 + 1)
    if len(raw) > 16 * 1024 or hashlib.sha256(raw).hexdigest() != LOCK_SHA256:
        fail("download lock differs from the reviewed lock")
    data = json.loads(raw)
    records = data["verified_archives"]
    if data["schema"] != 1 or len(records) != len(ARCHIVES):
        fail("unexpected toolchain download lock")
    for spec, entry in zip(ARCHIVES, records, strict=True):
        url = entry["url"]
        if (urlparse.urlsplit(url).path.rsplit("/", 1)[-1] != spec.name or
                (entry["bytes"], entry["sha256"]) != (spec.size, spec.sha)):
            fail("download lock does not match the offline archive pin")
        final = tuple(entry["allowed_final_hosts"])
        yield spec, ArchiveSource(url, final, final + tuple(entry.get("allowed_intermediate_hosts", ())))


def safe_url_text(url):
    return isinstance(url, str) and bool(url) and url.isascii() and all(32 < ord(c) < 127 for c in url)


def require_https(url, hosts):
    if safe_url_text(url):
        try:
            parts = urlparse.urlsplit(url)
            if (parts.scheme == "https" and parts.hostname in hosts and parts.port in (None, 443) and
                    parts.username is None and parts.password is None and not parts.fragment and
                    "\\" not in url):
                return
        except ValueError:
            pass
    fail("download URL is not allowed by the pinned HTTPS policy")


class NoAutomaticRedirect(urlrequest.HTTPRedirectHandler):
    # The default redirect handler drains the old response body. Never read redirect bodies.
    def http_error_302(self, req, fp, code, msg, headers):
        raise urlerror.HTTPError(req.full_url, code, msg, headers, fp)

    http_error_301 = http_error_303 = http_error_307 = http_error_308 = http_error_302


def download_proxy(source):
    # Snapshot Linux urllib precedence (lowercase overrides uppercase) once per archive.
    proxies = urlrequest.getproxies_environment()
    if any(urlrequest.proxy_bypass_environment(host, proxies) or
           urlrequest.proxy_bypass_environment(host + ":443", proxies)
           for host in source.hop_hosts):
        fail("archive proxy bypass is not allowed for a pinned HTTPS host")
    configured = proxies.get("https")
    if configured is None:
        if "all" in proxies or "http" in proxies:
            fail("archive HTTPS proxy requires a configured credential-free HTTP CONNECT route")
        return None
    if safe_url_text(configured) and re.fullmatch(
            r"http://(?:[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?|\[[0-9A-Fa-f:.]+\])(?::[0-9]{1,5})?",
            configured):
        try:
            parts = urlparse.urlsplit(configured)
            port = 80 if parts.port is None else parts.port
            if port > 0:
                host = parts.hostname
                return f"[{host}]:{port}" if ":" in host else f"{host}:{port}"
        except (TypeError, ValueError):
            pass
    fail("archive HTTPS proxy requires a configured credential-free HTTP CONNECT route")


class ExactHTTPSConnect(urlrequest.ProxyHandler):
    def __init__(self, proxy):
        # Disable the default handler's environment re-read, bypass and auth behavior.
        super().__init__({})
        self.proxy = proxy

    def https_open(self, request):
        if self.proxy is not None:
            # At urllib's open stage; the origin Host header was already prepared.
            request.set_proxy(self.proxy, "http")
        return None


def open_archive_response(source):
    opener = urlrequest.build_opener(ExactHTTPSConnect(download_proxy(source)), NoAutomaticRedirect())
    url = source.url
    for hop in range(MAX_REDIRECTS + 1):
        require_https(url, source.hop_hosts)
        request = urlrequest.Request(url, headers={"Accept-Encoding": "identity"})
        try:
            return opener.open(request, timeout=SOCKET_TIMEOUT)
        except urlerror.HTTPError as error:
            try:
                if error.code not in (301, 302, 303, 307, 308):
                    fail("archive server did not return HTTP 200")
                locations = error.headers.get_all("Location", []) if error.headers is not None else []
                if hop == MAX_REDIRECTS or len(locations) != 1 or not safe_url_text(locations[0]):
                    fail("archive redirect is ambiguous or exceeds the limit")
                try:
                    url = urlparse.urljoin(url, locations[0])
                except ValueError:
                    fail("archive redirect URL is malformed")
            finally:
                error.close()
    fail("archive redirect limit exceeded")


@contextmanager
def download_deadline():
    def expired(_signum, _frame):
        fail("archive download deadline exceeded")

    if signal.getitimer(signal.ITIMER_REAL) != (0.0, 0.0):
        fail("cannot arm archive download deadline while an alarm is active")
    handler = signal.signal(signal.SIGALRM, expired)
    try:
        signal.setitimer(signal.ITIMER_REAL, DOWNLOAD_SECONDS)
        yield
    finally:
        signal.setitimer(signal.ITIMER_REAL, 0)
        signal.signal(signal.SIGALRM, handler)


@contextmanager
def archive_directory(path):
    if ".." in path.parts or path.anchor not in ("", "/") or path == Path("/"):
        fail("archive directory must be an explicit non-root path without parent traversal")
    flags = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW | os.O_CLOEXEC
    fd = os.open("/" if path.is_absolute() else ".", flags)
    try:
        for part in (path.parts[1:] if path.is_absolute() else path.parts):
            child = os.open(part, flags, dir_fd=fd)
            os.close(fd)
            fd = child
        info = os.fstat(fd)
        if os.path.samestat(info, os.stat("/")):
            fail("archive directory must not be the filesystem root")
        if info.st_uid not in (0, os.geteuid()) or info.st_mode & 0o022:
            fail("unsafe archive directory ownership or write permissions")
        try:
            require_isolated_parent(Path(f"/proc/self/fd/{fd}").resolve(strict=True))
        except ValueError:
            fail("archive directory is inside an existing tool or cache directory")
        yield fd
    finally:
        os.close(fd)


def fetch_archive(parent, spec, source):
    if member_path(spec.name) != (spec.name,):
        fail("download archive name is not a single path component")
    try:
        os.stat(spec.name, dir_fd=parent, follow_symlinks=False)
    except FileNotFoundError:
        pass
    else:
        # Keep a byte-verified existing archive; refuse to replace any other object.
        with checked_snapshot(Path(f"/proc/self/fd/{parent}") / spec.name, spec):
            return False

    stage = ".dalveter-download-" + secrets.token_hex(16)
    flags = os.O_WRONLY | os.O_CREAT | os.O_EXCL | os.O_NOFOLLOW | os.O_CLOEXEC
    fd = os.open(stage, flags, 0o600, dir_fd=parent)
    try:
        with os.fdopen(fd, "wb") as target, download_deadline():
            try:
                with open_archive_response(source) as response:
                    require_https(response.geturl(), source.final_hosts)
                    if response.status != 200:
                        fail("archive server did not return HTTP 200")
                    length = response.headers.get_all("Content-Length", [])
                    if length and length != [str(spec.size)]:
                        fail("archive response length differs from the pin")
                    digest, left = hashlib.sha256(), spec.size
                    while left:
                        buf = response.read(min(left, 1024 * 1024))
                        if not buf or len(buf) > left:
                            fail("archive response body differs from the pinned length")
                        left -= len(buf)
                        digest.update(buf)
                        target.write(buf)
                    if response.read(1) or digest.hexdigest() != spec.sha:
                        fail("archive response length or SHA-256 differs from the pin")
            except (urlerror.URLError, http.client.HTTPException, TimeoutError):
                fail("archive transport failed")
            target.flush()
            os.fsync(target.fileno())
        publish_noreplace(parent, stage, spec.name)
    except BaseException:
        os.unlink(stage, dir_fd=parent)
        raise
    return True


def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--archives", type=Path, required=True, metavar="LOCAL_DIRECTORY")
    operation = cli.add_mutually_exclusive_group(required=True)
    operation.add_argument("--verify-only", action="store_true")
    operation.add_argument("--download", action="store_true",
                           help="fetch the four pinned archives into an existing --archives directory")
    operation.add_argument("--install", type=Path, metavar="NEW_DIRECTORY")
    args = cli.parse_args(argv)
    current = "bootstrap"
    try:
        if sys.version_info < (3, 11):
            fail("Python 3.11 or later is required")
        host = os.uname()
        if (host.sysname, host.machine) != ("Linux", "x86_64"):
            fail("only Linux x86_64 is supported")
        if args.download:
            sources = tuple(load_archive_sources())  # Verify the full lock before requesting any URL.
            with archive_directory(args.archives) as parent:
                for spec, source in sources:
                    current = spec.name
                    downloaded = fetch_archive(parent, spec, source)
                    print(f"{'DOWNLOADED' if downloaded else 'REUSED'} {spec.name} bytes={spec.size} SHA-256=VERIFIED")
            print("PASS archive download 4/4; archive layout, install, AGP, Robolectric, tests and packaging NOT RUN")
            return 0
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
        detail = "archive download failed" if args.download and isinstance(error, OSError) else error
        print(f"STOP {current}: {detail}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
