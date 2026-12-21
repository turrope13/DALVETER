#!/usr/bin/env python3
"""Emit one bounded report from a private, plain-console Gradle failure log.

No network or Gradle changes. Never send the input to the console or upload it.
Only fixed, project-approved coordinates and repository hostnames can be
printed. Unknown coordinates retain the first approved-host failure's metadata.
This is diagnostic classification, not a proof of what an origin served.
"""
import argparse
from dataclasses import dataclass, replace
from itertools import islice
import re
from typing import BinaryIO, Iterable, Iterator
from urllib.parse import urlsplit


_PREFIXES = {
    "dl.google.com": ("/dl/android/maven2/", "/android/maven2/"),
    "maven.google.com": ("/",),
    "repo.maven.apache.org": ("/maven2/",),
    "repo1.maven.org": ("/maven2/",),
    "plugins.gradle.org": ("/m2/",),
    "plugins-artifacts.gradle.org": ("/",),
}
_MIRROR = "maven-central.storage-download.googleapis.com"
_UNKNOWN = ("UNKNOWN", "UNKNOWN", "UNKNOWN")

# Reviewed public literals only. Catalog, plugin coordinates declared by it,
# and the SHA-512 instrumented SDK pins at DALVETER d955c7f. No group/version
# wildcards. Add a transitive only after separately vetting its exact GAV.
_APPROVED_GAVS = (
    ("com.android.application", "com.android.application.gradle.plugin", "8.7.3"),
    ("com.android.tools.build", "gradle", "8.7.3"),
    ("org.jetbrains.kotlin.android", "org.jetbrains.kotlin.android.gradle.plugin", "2.0.21"),
    ("org.jetbrains.kotlin.plugin.compose", "org.jetbrains.kotlin.plugin.compose.gradle.plugin", "2.0.21"),
    ("org.jetbrains.kotlin", "kotlin-gradle-plugin", "2.0.21"),
    ("org.jetbrains.kotlin", "compose-compiler-gradle-plugin", "2.0.21"),
    ("com.google.devtools.ksp", "com.google.devtools.ksp.gradle.plugin", "2.0.21-1.0.28"),
    ("com.google.devtools.ksp", "symbol-processing-gradle-plugin", "2.0.21-1.0.28"),
    ("androidx.compose", "compose-bom", "2024.12.01"),
    ("androidx.activity", "activity-compose", "1.9.3"),
    ("androidx.room", "room-compiler", "2.6.1"),
    ("androidx.room", "room-ktx", "2.6.1"),
    ("androidx.room", "room-runtime", "2.6.1"),
    ("org.robolectric", "robolectric", "4.14.1"),
    ("org.robolectric", "android-all-instrumented", "8.0.0_r4-robolectric-r1-i7"),
    ("org.robolectric", "android-all-instrumented", "8.1.0-robolectric-4611349-i7"),
    ("org.robolectric", "android-all-instrumented", "14-robolectric-10818077-i7"),
    ("org.robolectric", "android-all-instrumented", "15-robolectric-12650502-i7"),
)

_MAX_LINE = 4096
_MAX_BYTES = 4 * 1024 * 1024
_MAX_LINES = 50_000
_ENTRY = re.compile(r"^([ \t]*)>[ \t]+(.*)$")
_REQUEST = re.compile(r"^Could not (GET|HEAD|get resource) '([^'\s]{1,2048})'(\..*)?$")
_HTTP = re.compile(r"^\.\s+Received status code ([345][0-9]{2})(?:\s|$)")
_MARKER = re.compile(r"^\s*Plugin \[id: 'com\.android\.application', version: '8\.7\.3'(?:, apply: false)?\] was not found\b")
_CAUSES = (
    ("dns", re.compile(r"^(?:(?:java\.net\.)?UnknownHostException\b|Name or service not known|Temporary failure in name resolution)", re.I)),
    ("tls", re.compile(r"^(?:(?:javax\.net\.ssl\.)?SSLHandshakeException\b|PKIX path building failed|peer not authenticated)", re.I)),
    ("timeout", re.compile(r"^(?:(?:java\.net\.)?SocketTimeoutException\b|(?:Read|Connect|Connection) timed out)", re.I)),
    ("connect", re.compile(r"^(?:(?:java\.net\.)?ConnectException\b|Connection refused|Connection reset|No route to host)", re.I)),
)
_ARTIFACT_TAIL = re.compile(r"(?:-[A-Za-z0-9][A-Za-z0-9_.-]{0,29})?\.(?:pom|module|jar|aar)")


@dataclass(frozen=True)
class Finding:
    group: str = "-"
    artifact: str = "-"
    version: str = "-"
    hostname: str = "-"
    status: str = "-"
    kind: str = "unclassified"

    def format(self) -> str:
        return (f"gradle_failure group={self.group} artifact={self.artifact} "
                f"version={self.version} hostname={self.hostname} status={self.status} type={self.kind}")


def bounded_lines(stream: BinaryIO) -> Iterator[str]:
    """Stop, rather than scan past content that cannot be inspected safely."""
    remaining = _MAX_BYTES
    for _ in range(_MAX_LINES):
        if not remaining:
            return
        data = stream.readline(min(_MAX_LINE + 1, remaining))
        if not data or len(data) > _MAX_LINE:
            return
        if len(data) == remaining and not data.endswith(b"\n"):
            return
        remaining -= len(data)
        yield data.decode("utf-8", errors="replace")


def _repository_url(raw_url: str, allow_google_central: bool) -> Finding | None:
    try:
        url = urlsplit(raw_url)
        parsed_host = url.hostname
    except ValueError:
        return None
    if not parsed_host or url.scheme != "https" or url.netloc.lower() not in (parsed_host, parsed_host + ":443"):
        return None
    # Return only a constant copied from the registry, not the parsed value.
    host = next((name for name in _PREFIXES if name == parsed_host), None)
    if host:
        prefixes = _PREFIXES[host]
    elif allow_google_central and parsed_host == _MIRROR:
        host, prefixes = _MIRROR, ("/maven2/",)
    else:
        return None
    for group, artifact, version in _APPROVED_GAVS:
        relative = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}"
        for prefix in prefixes:
            base = prefix + relative
            if url.path.startswith(base) and _ARTIFACT_TAIL.fullmatch(url.path[len(base):]):
                return Finding(group, artifact, version, host, kind="repository_resolution")
    return Finding(*_UNKNOWN, host, kind="repository_resolution")


def first_failure(lines: Iterable[str], *, allow_google_central: bool = False) -> Finding:
    pending = marker = None
    pending_indent = -1
    pending_url = pending_method = ""
    for raw in islice(lines, _MAX_LINES):
        if len(raw) > _MAX_LINE:
            break
        line = raw.rstrip("\n\r")
        if not line.strip():
            # No causal attachment across a new diagnostic paragraph.
            if pending:
                return pending
            continue
        entry = _ENTRY.fullmatch(line)
        indent = len(entry[1].expandtabs(8)) if entry else -1
        request = _REQUEST.fullmatch(entry[2]) if entry else None
        if pending:
            if not entry or indent <= pending_indent:
                return pending
            if (request and pending_method == "get resource" and request[1] in ("GET", "HEAD")
                    and request[2] == pending_url):
                # Gradle wraps a deeper GET/HEAD with a same-URL resource failure.
                status = _HTTP.match(request[3] or "")
                if status:
                    return replace(pending, status=status[1], kind="http")
                pending_indent, pending_method = indent, request[1]
                continue
            if not request and pending_method in ("GET", "HEAD"):
                cause = entry[2].removeprefix("Caused by: ")
                for kind, pattern in _CAUSES:
                    if pattern.match(cause):
                        return replace(pending, kind=kind)
            return pending
        if request:
            candidate = _repository_url(request[2], allow_google_central)
            if candidate is None:
                continue
            status = _HTTP.match(request[3] or "")
            if status:
                return replace(candidate, status=status[1], kind="http")
            pending, pending_indent = candidate, indent
            pending_method, pending_url = request[1], request[2]
        elif _MARKER.match(line) and marker is None:
            marker = Finding(*_APPROVED_GAVS[0], kind="plugin_marker_unresolved")
    return pending or marker or Finding()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("private_log")
    parser.add_argument("--allow-google-central", action="store_true",
                        help="also recognize the official mirror in already-collected logs")
    args = parser.parse_args()
    try:
        with open(args.private_log, "rb") as stream:
            result = first_failure(bounded_lines(stream), allow_google_central=args.allow_google_central)
    except OSError:
        result = Finding(kind="log_unavailable")
    print(result.format())


if __name__ == "__main__":
    main()
