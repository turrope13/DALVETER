#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-ai-host-models.py" "$src/ai" "$scratch/AiHostModels.kt"
kotlinc -jvm-target 17 "$src/PlaceCoordinates.kt" "$src/core/SensitiveTextPolicy.kt" "$src/map/"{OfflineGeodesy,RouteGeometry,RouteLinkIntegrity}.kt "$src/search/"{GlobalSearchModels,GlobalSearchRanking,SearchIdentityPolicy,RouteSearchPolicy}.kt "$src/ai/"{AiModels,AiFollowUpPolicy,AiTopicRouting,AiDialogueContext,AiStemmer,AiTextPrivacy}.kt "$scratch/AiHostModels.kt" "$root/scripts/local/Cycle030Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
