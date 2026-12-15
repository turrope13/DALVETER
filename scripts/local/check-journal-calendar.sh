#!/usr/bin/env bash
# Pure local calendar analytics, no Room or Android build.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root/app/src/main/java/ru/dikora/app/data/journal/JournalCalendarAnalytics.kt" "$root/scripts/local/JournalCalendarChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
