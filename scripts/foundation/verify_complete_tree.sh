#!/system/bin/sh
# Verify complete regular-file tree against a trusted SHA-256 manifest.
# Trusted, quiescent local root only; no extraction or write to input.
set -eu
[ "$#" -eq 2 ] || { echo "usage: $0 trusted_root manifest.sha256" >&2; exit 2; }
[ -d "$1" ] && [ ! -L "$1" ] && [ -f "$2" ] || exit 2
root=$(realpath "$1")
manifest=$(realpath "$2")
HERE=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
export LC_ALL=C
TMP=$(mktemp -d "${TMPDIR:-$HERE}/dv-tree.XXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
trap 'exit 2' HUP INT TERM
sh "$HERE/manifest_merge_plan.sh" "$manifest" "$manifest" "$manifest" >/dev/null || exit 2
cut -c67- "$manifest" | sort > "$TMP/expected"
(cd "$root"; find . ! -type d ! -type f) > "$TMP/special"
[ ! -s "$TMP/special" ] || { echo "SPECIAL_ENTRY" >&2; cat "$TMP/special" >&2; exit 1; }
(cd "$root"; find . -type f) > "$TMP/found"
sort "$TMP/found" > "$TMP/actual"
if ! cmp -s "$TMP/actual" "$TMP/expected"; then
 echo "FILE_SET_MISMATCH" >&2
 comm -23 "$TMP/expected" "$TMP/actual" | sed 's/^/MISSING /' >&2
 comm -13 "$TMP/expected" "$TMP/actual" | sed 's/^/EXTRA /' >&2
 exit 1
fi
(cd "$root"; sha256sum -c "$manifest") > "$TMP/hash_log" || { cat "$TMP/hash_log" >&2; exit 1; }
printf 'PASS complete regular-file tree: %s files\n' "$(wc -l < "$TMP/expected" | tr -d ' ')"
