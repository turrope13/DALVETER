#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/"{PlaceCoordinates,PlaceStorage}.kt \
    "$src/map/"{RouteGeometry,OfflineGeodesy,OfflineMapCoverage,SavedPlaceCoverage}.kt \
    "$src/weather/"{WeatherModels,WeatherCachePolicy,WeatherMutationGuard,HomeWeatherPreview}.kt \
    "$src/knowledge/"{KnowledgeModels,KnowledgeBrowseScope,KnowledgeSearchRanking}.kt \
    "$root/scripts/local/Cycle056Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
