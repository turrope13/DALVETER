#!/usr/bin/env bash
# Only a vendor archive with SHA256 copied from official Android Developers.
set -euo pipefail
if [[ $# != 2 || ! "$2" =~ ^[a-fA-F0-9]{64}$ ]]; then
  echo 'Usage: bash .devcontainer/install-studio.sh /path/to/official-linux.tar.gz OFFICIAL_SHA256' >&2
  exit 2
fi
archive="$(realpath -- "$1")"
test -f "$archive"
printf '%s  %s\n' "$2" "$archive" | sha256sum -c -
dest="$HOME/.local/opt"
mkdir -p "$dest"
test ! -e "$dest/android-studio"
tar -tzf "$archive" | awk 'BEGIN{ok=1} /^\// || /(^|\/)\.\.(\/|$)/ || !/^android-studio(\/|$)/ {ok=0} END{exit !ok}'
tmp="$(mktemp -d "$dest/.studio.XXXXXX")"
trap 'rm -rf -- "$tmp"' EXIT
tar --no-same-owner --no-same-permissions -xzf "$archive" -C "$tmp"
test -x "$tmp/android-studio/bin/studio.sh"
mv "$tmp/android-studio" "$dest/android-studio"
printf '%s\n' 'Installed; launch manually from private XFCE desktop. No SDK licenses or build tasks were executed.'
