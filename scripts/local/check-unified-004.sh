#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/backup/ZipStreamReader.kt" "$src/backup/BackupInputPolicy.kt" "$src/journal/JournalHistoryFilter.kt" "$src/journal/JournalStatistics.kt" "$src/journal/FishingResultSelection.kt" "$scratch/JournalHostModels.kt" "$root/scripts/local/Unified004Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
