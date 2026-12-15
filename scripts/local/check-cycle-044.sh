#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/GpsFixPolicy.kt" "$src/map/OfflineGeodesy.kt" "$src/map/RouteGeometry.kt" "$src/map/RouteArea.kt" "$src/map/OfflineMapCoverage.kt" "$src/map/RouteNavigationGeometry.kt" "$src/map/MapCatalogIndexPolicy.kt" "$root/scripts/local/Cycle044Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
