#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/weather/WeatherModels.kt" "$src/weather/WeatherCachePolicy.kt" "$src/weather/MetForecastAdapter.kt" "$src/weather/MetResponsePolicy.kt" "$src/backup/RestoreAdmission.kt" "$src/weather/MetRetryStore.kt" "$src/weather/MetHttpsTransport.kt" "$src/weather/MetJsonDocument.kt" "$src/weather/MetRequestSession.kt" "$src/map/MapsforgePrefix.kt" "$src/map/MapOrphanRecovery.kt" "$src/backup/RestoreSnapshotStore.kt" "$src/backup/RestoreLiveReadbackVerifier.kt" "$src/backup/RestoreStorageRoots.kt" "$src/backup/RestoreCheckpointVerifier.kt" "$root/scripts/local/Unified011Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
