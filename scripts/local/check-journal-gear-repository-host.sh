#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/core/"{LocalTextQuery,StoredNumbers}.kt "$src/gear/"{GearModels,GearCare}.kt "$src/journal/"{JournalGearRepository,JournalGearHistory}.kt "$src/backup/RestoreAdmission.kt" "$src/backup/RestoreWriteBarrier.kt" "$root/scripts/local/Cycle040JournalGearChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" ru.dikora.app.data.journal.Cycle040JournalGearChecksKt
