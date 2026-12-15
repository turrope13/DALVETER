#!/system/bin/sh
# Verify a TSV allowlisted res path/hash list against a trusted extracted project.
# Input: path TAB sha256. No writes. No JSON parsing.
set -eu
[ "$#" -eq 2 ] || { echo "usage: $0 project_root manifest.tsv" >&2; exit 2; }
root=$1
manifest=$2
[ -d "$root" ] && [ ! -L "$root" ] && [ -f "$manifest" ] || exit 2
awk -F '\t' '
NF!=2 || $1 !~ /^app\/src\/main\/res\/[a-z0-9-]+\/[a-z0-9_]+[.](png|webp|xml|jpg|ttf)$/ || length($2)!=64 || $2 !~ /^[0-9a-f]+$/ || seen[$1]++ {bad=1}
END {if(NR==0 || bad)exit 1}
' "$manifest" || { echo "INVALID_MANIFEST" >&2; exit 1; }
tab=$(printf '\t')
while IFS="$tab" read -r path expected || [ -n "${path:-}" ]; do
  f=$root/$path
  parent=$root
  oldifs=$IFS; IFS=/; set -- $path; IFS=$oldifs
  for component; do
    parent=$parent/$component
    [ ! -L "$parent" ] || { echo "SYMLINK $path" >&2; exit 1; }
  done
  [ -f "$f" ] || { echo "MISSING $path" >&2; exit 1; }
  result=$(sha256sum "$f")
  actual=${result%% *}
  [ "$actual" = "$expected" ] || { echo "HASH_MISMATCH $path" >&2; exit 1; }
  printf '%s\tPASS\n' "$path"
done < "$manifest"
