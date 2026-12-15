#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
src="$root/app/src/main/java/ru/dikora/app/data/map"
kotlinc -jvm-target 17 "$src/MapsforgePrefix.kt" "$src/MapImportCopy.kt" "$root/scripts/local/MapImportCopyChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
