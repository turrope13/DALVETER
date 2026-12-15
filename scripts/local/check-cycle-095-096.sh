#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 "$root/scripts/local/extract-journal-models.py" "$src/data/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
kotlinc -jvm-target 17 "$scratch/JournalHostModels.kt" "$src/data/journal/FishingResultSelection.kt" "$src/data/journal/JournalRowIntegrity.kt" "$src/ui/theme/DikoraLayoutPolicy.kt" "$root/scripts/local/Cycle095096Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
