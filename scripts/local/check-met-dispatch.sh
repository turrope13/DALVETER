#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/weather"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/"{WeatherModels,WeatherCachePolicy,MetForecastAdapter,MetJsonDocument,MetResponsePolicy,MetCacheTransaction,MetCacheWarning,MetRetryStore,MetHttpsTransport,MetRequestSession,MetRefreshPipeline}.kt \
  "$src/../backup/RestoreAdmission.kt" "$root/scripts/local/MetDispatchChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
