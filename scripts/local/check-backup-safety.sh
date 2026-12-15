#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/backup"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/BackupInputPolicy.kt" "$src/BackupJsonGuard.kt" "$src/RestoreCheckpointVerifier.kt" "$src/RestoreSnapshotStore.kt" "$src/RestoreStorageRoots.kt" "$root/scripts/local/BackupSafetyChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
