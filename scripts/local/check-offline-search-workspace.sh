#!/usr/bin/env bash
# Pure cache-free offline search logic; no Android runtime or packaging.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
core="$root/app/src/main/java/ru/dikora/app/data/core"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$core/OfflineSearch.kt" "$core/LocalTextQuery.kt" "$root/scripts/local/OfflineSearchWorkspaceChecks.kt" -include-runtime -d "$scratch/offline-search.jar"
java -jar "$scratch/offline-search.jar"
