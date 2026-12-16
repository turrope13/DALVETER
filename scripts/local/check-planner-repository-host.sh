#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
python3 - "$src/planner/PlannerStorage.kt" "$scratch/Contract.kt" <<'PY'
import re,sys,pathlib
s=pathlib.Path(sys.argv[1]).read_text()
m=re.search(r'(?m)^interface PlannerStorage \{\n[\s\S]*?^\}',s)
assert m
pathlib.Path(sys.argv[2]).write_text('package ru.dikora.app.data.planner\n'+m.group())
PY
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/core/"{LocalTextQuery,StoredNumbers}.kt "$src/gear/"{GearModels,GearCare}.kt "$src/planner/"{PlannerModels,PlannerRepository,TripHistory,TripResourceProfile,ExpeditionResources}.kt "$src/backup/RestoreAdmission.kt" "$src/backup/RestoreWriteBarrier.kt" "$scratch/Contract.kt" "$scratch/JournalHostModels.kt" "$root/scripts/local/Cycle039PlannerRepositoryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" ru.dikora.app.data.planner.Cycle039PlannerRepositoryChecksKt
