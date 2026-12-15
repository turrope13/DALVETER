#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/weather"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/WeatherModels.kt" "$src/HomeWeatherPreview.kt" "$src/WeatherMutationGuard.kt")
[[ ! -f "$src/WeatherCachePolicy.kt" ]] || files+=("$src/WeatherCachePolicy.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/WeatherCacheChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
