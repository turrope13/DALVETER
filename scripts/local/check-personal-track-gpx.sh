#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/map/OfflineGeodesy.kt" "$src/map/RouteDocumentIO.kt" "$src/map/PersonalTrackRecorder.kt" "$src/backup/RestoreAdmission.kt" "$src/map/PersonalTrackStore.kt" "$src/map/PersonalTrackGpx.kt" "$root/scripts/local/PersonalTrackGpxChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
