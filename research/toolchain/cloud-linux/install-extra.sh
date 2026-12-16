#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
install_google() {
  local zip=$1 hash=$2 dest=$3 root=$4
  local tmp
  [[ ! -d $dest ]] || return
  curl -fsSL --retry 1 --connect-timeout 10 --max-time 150 "https://dl.google.com/android/repository/$zip" -o "downloads/$zip.part"
  printf '%s  %s\n' "$hash" "downloads/$zip.part" | sha1sum -c -
  mv -- "downloads/$zip.part" "downloads/$zip"
  tmp=$(mktemp -d "$PWD/extract.XXXXXX")
  unzip -q "downloads/$zip" -d "$tmp"
  test -d "$tmp/$root"
  mkdir -p "$(dirname "$dest")"
  mv -T "$tmp/$root" "$dest"
  rmdir "$tmp"
  echo "installed $zip"
}
install_google build-tools_r34-linux.zip d6d58e0c6925a9e4d9a541e84cd1f405c2f9d2a9 sdk/build-tools/34.0.0 android-14 & first=$!
install_google emulator-linux_x64-17187113.zip 632639d71ab7f72fd5c4a25c8c1a91371e3027f9 sdk/emulator emulator & second=$!
status=0
wait "$first" || status=1
wait "$second" || status=1
exit "$status"
