#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/map/MapsforgePrefix.kt" "$src/map/MapOrphanRecovery.kt" "$src/weather/WeatherModels.kt" "$src/weather/WeatherCachePolicy.kt" "$src/weather/MetForecastAdapter.kt" "$src/weather/MetResponsePolicy.kt" "$src/backup/RestoreAdmission.kt" "$src/weather/MetRetryStore.kt" "$root/scripts/local/Unified008Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
