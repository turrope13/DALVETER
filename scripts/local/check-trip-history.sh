#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/data/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
files=("$src/data/core/LocalTextQuery.kt" "$src/data/core/StoredNumbers.kt" "$src/data/gear/GearModels.kt" "$src/data/gear/GearCare.kt" "$src/data/planner/PlannerModels.kt" "$src/data/planner/TripResourceProfile.kt" "$src/data/planner/ExpeditionResources.kt")
[[ ! -f "$src/data/planner/TripHistory.kt" ]] || files+=("$src/data/planner/TripHistory.kt")
kotlinc -jvm-target 17 "${files[@]}" "$scratch/JournalHostModels.kt" "$root/scripts/local/TripHistoryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
