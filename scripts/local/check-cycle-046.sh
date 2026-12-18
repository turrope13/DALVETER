#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
python3 - "$src/planner/PlannerGearPreparationStore.kt" "$scratch/PreparationModels.kt" <<'PY'
import sys,pathlib
s=pathlib.Path(sys.argv[1]).read_text()
a=s.index('data class PlannerGearPreparationState('); b=s.index('sealed interface PlannerGearPreparationLoadResult',a)
pathlib.Path(sys.argv[2]).write_text('package ru.dikora.app.data.planner\n'+s[a:b])
PY
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/core/StoredNumbers.kt" "$src/gear/GearModels.kt" "$src/gear/GearCare.kt" "$src/gear/GearAttention.kt" "$src/planner/PlannerModels.kt" "$src/planner/TripResourceProfile.kt" "$src/planner/ExpeditionResources.kt" "$src/planner/TripInsights.kt" "$root/app/src/main/java/ru/dikora/app/ui/screens/PlannerWorkspace.kt" "$scratch/JournalHostModels.kt" "$scratch/PreparationModels.kt" "$root/scripts/local/Cycle046Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
