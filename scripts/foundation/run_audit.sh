#!/system/bin/sh
# Local read-only preflight, not a release gate.
set -eu
[ "$#" -eq 4 ] || { echo "usage: $0 catalog.toml registry.tsv gradle.zip wrapper.jar" >&2; exit 2; }
HERE=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
TMP=$(mktemp -d "${TMPDIR:-${HERE}}/dalveter-preflight.XXXXXX")
trap 'rm -rf -- "$TMP"' EXIT
trap 'exit 1' HUP INT TERM
sh "$HERE/verify_gradle_89.sh" "$3" "$4"
sh "$HERE/catalog_audit.sh" "$1" > "$TMP/catalog.tsv"
sh "$HERE/registry_audit.sh" "$TMP/catalog.tsv" "$2"
echo 'PRECHECK_PASS: checksums and declared registry structure only'
echo 'RELEASE_STATUS: NOT_ASSESSED'
