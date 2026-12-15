#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-ai-host-models.py" "$src/ai" "$scratch/AiHostModels.kt"
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/core/OfflineOverviewPolicy.kt" "$src/core/SensitiveTextPolicy.kt" "$src/ai/AiModels.kt" "$src/ai/AiFollowUpPolicy.kt" "$src/ai/AiTopicRouting.kt" "$src/ai/AiDialogueContext.kt" "$src/ai/AiStemmer.kt" "$src/ai/AiTextPrivacy.kt" "$scratch/AiHostModels.kt" "$root/scripts/local/Cycle026Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
