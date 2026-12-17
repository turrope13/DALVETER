#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/map/OfflineGeodesy.kt" \
    "$src/map/RouteGeometry.kt" "$src/map/OfflineMapCoverage.kt" "$src/map/MapVerificationProbe.kt" \
    "$root/scripts/local/MapVerificationProbeChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
