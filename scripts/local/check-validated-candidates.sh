#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/data/map/OfflineGeodesy.kt" "$src/data/core/FieldCalculations.kt" "$src/data/planner/ExpeditionResources.kt" "$src/data/safety/SafetyDeadlineStatus.kt" "$src/data/map/RouteSketch.kt" "$src/data/core/SensitiveTextPolicy.kt" "$src/data/PlaceCoordinates.kt" "$src/data/map/RouteGeometry.kt" "$src/data/safety/SafetyModels.kt" "$root/scripts/local/CandidateRegression.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar" | tee "$scratch/results.tsv"
awk -F '\t' '$1=="RESULT"{n++;if($3!=$4)bad=1}END{exit !(n==6&&!bad)}' "$scratch/results.tsv"
