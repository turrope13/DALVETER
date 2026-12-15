#!/system/bin/sh
# Read-only WebP dimension review of a quiescent app/src/main tree.
# Exit 0 all headers within budget, 1 over budget, 2 malformed/unreadable.
set -eu
[ "$#" -ge 1 ] && [ "$#" -le 2 ] || { echo "usage: webp-resource-audit.sh MAIN [MAX_PIXELS]" >&2; exit 2; }
[ -d "$1/assets" ] && [ -d "$1/res" ] || exit 2
root=$(cd "$1" && pwd -P)
limit=${2:-12000000}
case "$limit" in ''|*[!0-9]*) exit 2;; esac
LC_ALL=C awk -v n="$limit" 'BEGIN {exit !(n+0>=1 && n+0<=4294967295)}' || exit 2
parser=$(cd "$(dirname "$0")" && pwd -P)/webp-header.awk
tmp=$(mktemp -d "./dalveter-webp.XXXXXX")
tmp=$(cd "$tmp" && pwd -P)
trap 'rm -f "$tmp/files" "$tmp/sorted" "$tmp/header"; rmdir "$tmp"' EXIT
case "$tmp/" in "$root/"*) echo "run outside audited tree" >&2; exit 2;; esac
cd "$root"
find assets res -type f -iname '*.webp' -print > "$tmp/files"
LC_ALL=C sort "$tmp/files" > "$tmp/sorted"
printf 'status\twidth\theight\trgba8_bytes\tfile_bytes\tpath\n'
result=0
count=0
while IFS= read -r p; do
  [ -f "$p" ] && [ ! -L "$p" ] || exit 2
  size=$(stat -c %s "$p") || exit 2
  rc=0
  od -An -v -tu1 -N30 "$p" > "$tmp/header" || exit 2
  row=$(LC_ALL=C awk -v size="$size" -v limit="$limit" -f "$parser" "$tmp/header") || rc=$?
  case "$rc" in 0|1|2) ;; *) rc=2;; esac
  [ -n "$row" ] || row=$(printf 'INVALID\t0\t0\t0')
  [ "$rc" -le "$result" ] || result=$rc
  printf '%s\t%s\t%s\n' "$row" "$size" "$p"
  count=$((count+1))
done < "$tmp/sorted"
[ "$count" -gt 0 ] || { echo "No WebP resources inspected" >&2; exit 2; }
echo "Inspected $count WebP headers; not full decode or runtime memory measurement." >&2
exit "$result"
