#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
src="$root/app/src/main/java/ru/dikora/app/data/armory"
kotlinc -jvm-target 17 "$src/ArmoryDocuments.kt" "$src/ArmoryBackup.kt" "$root/scripts/local/ArmoryBackupChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
