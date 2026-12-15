#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
kotlinc -jvm-target 17 "$src/map/RouteLinkIntegrity.kt" "$src/core/"{LocalTextQuery,LocalStorageUsage,StoredNumbers,SensitiveTextPolicy}.kt "$src/gear/"{GearModels,GearCare}.kt "$src/planner/"{PlannerModels,TripResourceProfile,ExpeditionResources,TripHistory}.kt "$src/backup/ZipStreamReader.kt" "$src/ai/"{AiFollowUpPolicy,AiTextPrivacy}.kt "$scratch/JournalHostModels.kt" "$root/scripts/local/Cycle031Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
