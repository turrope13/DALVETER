#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/backup/RestoreAdmission.kt" "$src/backup/BackupJsonGuard.kt" "$src/LegacyTripDocument.kt" "$root/scripts/local/LegacyTripDocumentChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
