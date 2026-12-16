#!/system/bin/sh
# Offline baseline regression for Foundation tooling. No app build or mutation.
set -eu
[ "$#" -eq 4 ] || { echo "usage: $0 trusted_project_root full_manifest gradle_zip resources.tsv" >&2; exit 2; }
root=$(realpath "$1")
manifest=$(realpath "$2")
gradle=$(realpath "$3")
resources=$(realpath "$4")
HERE=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
export LC_ALL=C
TMP=$(mktemp -d "${TMPDIR:-$HERE}/dv-regress.XXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
trap 'exit 2' HUP INT TERM
sh "$HERE/verify_complete_tree.sh" "$root" "$manifest"
echo "PASS tree verification"
sh "$HERE/run_audit.sh" "$root/gradle/libs.versions.toml" "$HERE/licenses.tsv" "$gradle" "$root/gradle/wrapper/gradle-wrapper.jar"
echo "PASS dependency preflight"
sh "$HERE/resource_hash_audit.sh" "$root" "$resources" > "$TMP/resources.tsv"
echo "PASS UI resource hashes $(wc -l < "$TMP/resources.tsv")"
# File list only from verified, portable baseline manifest, not from untrusted JSON.
awk 'substr($0,67) ~ /^\.\/app\/src\/main\/assets\/knowledge\/photos\/[0-9a-f]+[.]webp$/ {print substr($0,67)}' "$manifest" > "$TMP/photos"
[ -s "$TMP/photos" ] || { echo "NO_PHOTOS" >&2; exit 1; }
while IFS= read -r path; do sh "$HERE/webp_envelope.sh" "$root/$path" > /dev/null; done < "$TMP/photos"
echo "PASS WebP envelope count $(wc -l < "$TMP/photos")"
sh "$HERE/manifest_merge_plan.sh" "$manifest" "$manifest" "$manifest" > "$TMP/plan.tsv"
awk -F '\t' 'NR>1 && $2!="UNCHANGED"{bad=1} END{if(NR<2 || bad)exit 1}' "$TMP/plan.tsv"
echo "PASS self-merge plan"
# Also exercise the scoped verifier on a representative small manifest.
grep -E '  \./(gradle/libs.versions.toml|gradle/wrapper/gradle-wrapper.jar)$' "$manifest" > "$TMP/scoped.sha256"
[ "$(wc -l < "$TMP/scoped.sha256")" -eq 2 ]
sh "$HERE/verify_manifest_files.sh" "$root" "$TMP/scoped.sha256"
echo "PASS scoped file verifier"
echo "REGRESSION_PASS: local baseline checks only"
echo "RELEASE_STATUS: NOT_ASSESSED"
