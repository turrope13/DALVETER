#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/backup/RestoreStorageRoots.kt" "$src/backup/RestoreCheckpointVerifier.kt" "$src/backup/RestoreSnapshotStore.kt" "$src/backup/RestoreSnapshotReferenceStore.kt" "$src/map/MapUnlinkGuard.kt" "$src/map/MapRemovalTransaction.kt" "$root/scripts/local/Unified013Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
