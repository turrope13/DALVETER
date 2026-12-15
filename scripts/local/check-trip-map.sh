#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=(data/PlaceCoordinates.kt data/map/OfflineGeodesy.kt data/map/RouteGeometry.kt data/core/FieldCalculations.kt)
for name in OfflineMapCoverage MapsforgePrefix; do if [[ -f "$src/data/map/$name.kt" ]]; then files+=("data/map/$name.kt"); fi; done
for i in "${!files[@]}"; do files[$i]="$src/${files[$i]}"; done
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/TripMapChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
