#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=(data/PlaceCoordinates.kt data/map/OfflineGeodesy.kt data/map/RouteGeometry.kt data/map/RouteDocumentIO.kt data/core/FieldCalculations.kt ui/map/OnlineMapProjection.kt ui/map/OnlineTileCoordinates.kt ui/map/OnlineTileLayout.kt)
files+=(data/map/OfflineMapInitialViewport.kt data/map/MapViewport.kt data/map/OfflineMapCoverage.kt data/map/MapVerificationProbe.kt data/map/RouteSketch.kt data/map/RouteGpx.kt data/GpsFixPolicy.kt)
for i in "${!files[@]}"; do files[$i]="$src/${files[$i]}"; done
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/MapFieldChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
