#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/map/MapViewport.kt" "$src/map/MapViewportIdentity.kt" "$src/map/MapViewportRecord.kt" "$root/app/src/main/java/ru/dikora/app/ui/map/OnlineMapProjection.kt" "$root/scripts/local/MapViewportRecordChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
