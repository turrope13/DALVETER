#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
python3 "$root/scripts/local/extract-ai-host-models.py" "$src/ai" "$scratch/AiHostModels.kt"
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/core/StoredNumbers.kt" "$src/core/SmartTasks.kt" "$src/core/SensitiveTextPolicy.kt" "$src/gear/GearModels.kt" "$src/gear/GearCare.kt" "$src/gear/GearInventoryAnalytics.kt" "$src/gear/GearAttention.kt" "$src/gear/GearPackCalculator.kt" "$src/gear/GearTripPacking.kt" "$src/planner/PlannerModels.kt" "$src/planner/TripResourceProfile.kt" "$src/planner/ExpeditionResources.kt" "$src/journal/FishingResultSelection.kt" "$src/journal/PersonalActivitySummary.kt" "$src/knowledge/KnowledgeModels.kt" "$src/knowledge/KnowledgeBrowseScope.kt" "$src/knowledge/KnowledgeSearchRanking.kt" "$src/ai/AiModels.kt" "$src/ai/AiStemmer.kt" "$src/ai/AiTextPrivacy.kt" "$src/ai/CrossDomainAnalyticsEngine.kt" "$scratch/JournalHostModels.kt" "$scratch/AiHostModels.kt" "$root/scripts/local/Cycle025Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
