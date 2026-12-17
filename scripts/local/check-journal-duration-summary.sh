#!/usr/bin/env bash
# Compile exact extracted Room models, without Android or packaging.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
source_dir="$root/app/src/main/java/ru/dikora/app/data/journal"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$source_dir/JournalDatabase.kt" "$scratch/JournalModels.kt"
kotlinc -jvm-target 17 "$source_dir/JournalDurationSummary.kt" "$source_dir/FishingResultSelection.kt" "$scratch/JournalModels.kt" "$root/scripts/local/JournalDurationSummaryChecks.kt" -include-runtime -d "$scratch/journal-duration.jar"
java -jar "$scratch/journal-duration.jar"
