#!/usr/bin/env bash
# Test an exact Google-signed Android CLI package without installing it system-wide.
set -euo pipefail
umask 077
version=1.1.17205650
fingerprint=EB4C1BFD4F042F6DDDCCEC917721F63BD38B4796
test "$(uname -s)" = Linux
test "$(uname -m)" = x86_64
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work"/{gnupg,lists/partial,cache/archives/partial,download,home,empty,extract}
chmod 700 "$work/gnupg"
export GNUPGHOME="$work/gnupg"
curl --fail --silent --show-error --proto '=https' --max-time 45 -o "$work/google.asc" https://dl.google.com/linux/linux_signing_key.pub
gpg --batch --import "$work/google.asc"
gpg --batch --with-colons --fingerprint "$fingerprint" > "$work/fingerprint.txt"
grep -q "^fpr:::::::::$fingerprint:" "$work/fingerprint.txt"
gpg --batch --export "$fingerprint" > "$work/google.gpg"
test -s "$work/google.gpg"
printf 'deb [arch=amd64 signed-by=%s] https://dl.google.com/android/cli/latest/debian/ stable main\n' "$work/google.gpg" > "$work/sources.list"
printf 'Dir::Etc::parts "-";\nDir::Etc::main "-";\n' > "$work/apt.conf"
export APT_CONFIG="$work/apt.conf"
opts=(-o "Dir::Etc::sourcelist=$work/sources.list" -o Dir::Etc::sourceparts=- -o "Dir::State::lists=$work/lists" -o "Dir::Cache=$work/cache" -o "APT::Sandbox::User=$(id -un)" -o Acquire::AllowInsecureRepositories=false -o Acquire::AllowDowngradeToInsecureRepositories=false -o APT::Get::AllowUnauthenticated=false -o Acquire::Retries=0 -o Acquire::https::Timeout=30 -o APT::Update::Error-Mode=any)
apt-get "${opts[@]}" update
# Require the documented exact release, allowing only a Debian packaging revision.
mapfile -t matches < <(apt-cache "${opts[@]}" madison android-cli | awk -F '|' '{gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2); print $2}' | grep -E '^1\.1\.17205650(-[0-9]+)?$' | sort -u)
if [[ "${#matches[@]}" -ne 1 ]]; then
  printf 'BLOCKED: exact release %s is absent or ambiguous in signed metadata\n' "$version" >&2
  exit 1
fi
package_version="${matches[0]}"
cd "$work/download"
apt-get "${opts[@]}" download "android-cli=$package_version"
shopt -s nullglob
packages=(android-cli_*.deb)
test "${#packages[@]}" -eq 1
deb="${packages[0]}"
test "$(dpkg-deb -f "$deb" Package)" = android-cli
test "$(dpkg-deb -f "$deb" Architecture)" = amd64
test "$(dpkg-deb -f "$deb" Version)" = "$package_version"
# apt verifies archive integrity against the signed Packages index.
printf 'Verified package: %s\n' "$package_version"
printf '%s  %s\n' 393800a0d3ad1d1620bc7a3a8396a42df35cb8061c89aec6105f71934f28183c "$deb" | sha256sum -c
# Extract data only. Do not execute Debian maintainer scripts.
dpkg-deb -x "$deb" "$work/extract"
mapfile -d '' -t executables < <(find "$work/extract" -type f -name android -perm /111 -print0)
test "${#executables[@]}" -eq 1
exe="${executables[0]}"
printf '%s\n' '--no-metrics' > "$work/home/.androidrc"
cd "$work/empty"
# No repository files, inherited credentials, Android SDK changes, model calls or build.
run_cli() {
  timeout 45s env -i HOME="$work/home" PATH=/usr/bin:/bin LANG=C.UTF-8 XDG_CONFIG_HOME="$work/home/config" XDG_CACHE_HOME="$work/home/cache" XDG_DATA_HOME="$work/home/data" "$exe" --no-metrics "$@"
}
run_cli --version | tee "$work/version.txt"
grep -Fq "$version" "$work/version.txt"
run_cli --help > "$work/help.txt"
test -s "$work/help.txt"
printf 'PASS: signed Android CLI version/help probe; no APK or device operation.\n'
# Fixed public query only: do not transmit project code, user data or secrets.
# The documentation backend may download its own index, so bound time and file output.
run_docs() {
  (
    # Bash uses 1024-byte blocks here; allow a bounded 512 MiB index file.
    ulimit -f 524288
    timeout 120s env -i HOME="$work/home" PATH=/usr/bin:/bin LANG=C.UTF-8 XDG_CONFIG_HOME="$work/home/config" XDG_CACHE_HOME="$work/home/cache" XDG_DATA_HOME="$work/home/data" "$exe" --no-metrics docs "$@"
  )
}
run_docs search 'Android Room database migration testing' > "$work/docs-search.txt"
# Treat results as data; only use a strictly matched Knowledge Base URL.
python3 - "$work/docs-search.txt" "$work/kb-url.txt" <<'PY'
import re
import sys
from pathlib import Path
p = Path(sys.argv[1])
if p.stat().st_size > 2 * 1024 * 1024:
    raise SystemExit("BLOCKED: search response exceeds 2 MiB")
text = p.read_text(encoding="utf-8")
urls = list(dict.fromkeys(re.findall(r"kb://android/[A-Za-z0-9_/-]+", text)))
urls = [u for u in urls if "migration" in u.lower() or "room" in u.lower()]
if not urls:
    raise SystemExit("BLOCKED: no matching Room/migration knowledge-base URL")
Path(sys.argv[2]).write_text(urls[0], encoding="utf-8")
print("Official documentation candidate:", urls[0])
PY
run_docs fetch "$(cat "$work/kb-url.txt")" > "$work/docs-article.txt"
test -s "$work/docs-article.txt"
python3 - "$work/docs-article.txt" <<'PY'
import sys
from pathlib import Path
p = Path(sys.argv[1])
if p.stat().st_size > 2 * 1024 * 1024:
    raise SystemExit("BLOCKED: article exceeds 2 MiB")
body = p.read_text(encoding="utf-8")
if len(body) < 300 or "migration" not in body.lower():
    raise SystemExit("BLOCKED: response lacks sufficient migration content")
print("Documentation response size:", p.stat().st_size, "bytes")
PY
printf 'PASS: official Android documentation search and fetch; no model call requested.\n'
