#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/core/SensitiveTextPolicy.kt" "$src/map/"{OfflineGeodesy,RouteGeometry,PersonalRouteStatistics}.kt "$src/search/"{GlobalSearchModels,GlobalSearchRanking,GlobalSearchSelection,SearchIdentityPolicy,RouteSearchPolicy}.kt "$root/scripts/local/Cycle029Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
