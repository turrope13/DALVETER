#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/weather"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/WeatherModels.kt" "$src/WeatherCachePolicy.kt" "$src/MetForecastAdapter.kt" "$src/MetJsonDocument.kt" "$root/scripts/local/MetJsonDocumentChecks.kt" "$src/MetResponsePolicy.kt" "$src/MetCacheTransaction.kt" "$src/MetRetryStore.kt" "$src/../backup/RestoreAdmission.kt" "$root/scripts/local/MetForecastChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
