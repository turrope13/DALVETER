#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/data/PlaceCoordinates.kt" "$src/data/map/OfflineGeodesy.kt" "$src/data/map/RouteGeometry.kt" "$src/data/map/RouteTileEstimate.kt" "$root/scripts/local/RouteTileEstimateChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
