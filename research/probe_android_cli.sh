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
sha256sum "$deb"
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
