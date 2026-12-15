#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
src="$root/app/src/main/java/ru/dikora/app/data"
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
kotlinc -jvm-target 17 "$scratch/JournalHostModels.kt" \
    "$src/core/LocalTextQuery.kt" \
    "$src/journal/"{JournalActivityComparison,JournalActivitySource,JournalStatistics,JournalHistoryFilter,FishingResultSelection}.kt \
    "$root/scripts/local/JournalActivityComparisonChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
