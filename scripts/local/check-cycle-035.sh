#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/PlaceCoordinates.kt" "$src/PlaceStorage.kt" "$src/map/WeatherMapPlacePolicy.kt" "$src/weather/"{WeatherModels,WeatherCachePolicy,WeatherMutationGuard,WeatherDiaryQuery}.kt "$root/scripts/local/Cycle035Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
