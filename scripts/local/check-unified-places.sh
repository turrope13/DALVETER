#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
src=app/src/main/java/ru/dikora/app/data
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/PlaceCoordinates.kt" "$src/PlaceStorage.kt" "$src/map/OfflineGeodesy.kt" "$src/map/NearbySavedPlaces.kt" scripts/local/UnifiedPlaceChecks.kt -include-runtime -d "$out/checks.jar"
java -jar "$out/checks.jar"
