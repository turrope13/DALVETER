#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
base="$root/app/src/main/java/ru/dikora/app"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
python3 "$root/scripts/local/extract-journal-models.py" "$base/data/journal/JournalDatabase.kt" "$scratch/Models.kt"
kotlinc -jvm-target 17 -cp "$coroutines" "$scratch/Models.kt" "$base/ui/screens/HomeJournalState.kt" "$root/scripts/local/HomeJournalChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" ru.dikora.app.ui.screens.HomeJournalChecksKt
