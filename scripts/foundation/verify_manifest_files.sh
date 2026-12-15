#!/system/bin/sh
# Read-only verification of declared file bytes under a trusted, quiescent root.
# Requires a complete or explicitly scoped manifest, does not detect unlisted files.
set -eu
[ "$#" -eq 2 ] || { echo "usage: $0 trusted_root manifest.sha256" >&2; exit 2; }
root=$1
m=$2
[ -d "$root" ] && [ ! -L "$root" ] && [ -f "$m" ] && [ -s "$m" ] || exit 2
HERE=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
sh "$HERE/manifest_merge_plan.sh" "$m" "$m" "$m" >/dev/null || exit 2
while IFS= read -r line || [ -n "${line:-}" ]; do
 expected=${line%% *}
 path=${line#*  ./}
 parent=$root
 oldIFS=$IFS; IFS=/; set -- $path; IFS=$oldIFS
 for part; do
  parent=$parent/$part
  [ ! -L "$parent" ] || { echo "SYMLINK $path" >&2; exit 1; }
 done
 [ -f "$parent" ] || { echo "MISSING $path" >&2; exit 1; }
 out=$(sha256sum "$parent")
 actual=${out%% *}
 [ "$actual" = "$expected" ] || { echo "MISMATCH $path" >&2; exit 1; }
 printf '%s\tPASS\n' "$path"
done < "$m"
