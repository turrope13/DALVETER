#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/data/PlaceCoordinates.kt" "$src/data/map/OfflineGeodesy.kt" "$src/data/map/RouteGeometry.kt" "$src/data/map/OfflineMapCoverage.kt" "$src/data/map/OfflineMapCatalogModels.kt" "$src/ui/map/MapLayerPolicy.kt" "$root/scripts/local/MapLayerPolicyChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
