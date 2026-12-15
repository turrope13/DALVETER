#!/system/bin/sh
set -eu
[ "$#" = 1 ] || exit 2
[ -f "$1" ] && [ ! -L "$1" ] || exit 3
BASE="/sdcard/Download/DALVETER_DEV_LAB/CONTEXT_LAB_011"
T=$(mktemp "$BASE/compact.XXXXXXXX")
trap 'rm -f "$T"' EXIT
sh "$BASE/compact.sh" "$1" > "$T"
if [ "$(wc -c < "$T")" -lt "$(wc -c < "$1")" ]; then
  cat "$T"
else
  cat "$1"
fi
