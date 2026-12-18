#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/map/OfflineGeodesy.kt" "$src/map/RouteDocumentIO.kt" "$src/map/PersonalTrackRecorder.kt" "$src/backup/RestoreAdmission.kt" "$src/map/PersonalTrackStore.kt" "$src/map/PersonalTrackGpx.kt" "$src/map/TrackGpxPreview.kt" "$root/scripts/local/TrackGpxPreviewChecks.kt" -include-runtime -d "$scratch/checks.jar"
if [[ $# -gt 0 ]]; then
    printf '%s  %s\n' '9e4d1988b862edbe556305b130f8f6f1b29864fefd0dc02d5dab04ccdd1f34d6' "$1" | sha256sum -c -
fi
java -jar "$scratch/checks.jar" "$@"
