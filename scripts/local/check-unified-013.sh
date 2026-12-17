#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Real backup readback types; the Android-only file adapter fails if entered by a host fixture.
cat > "$scratch/AtomicFile.kt" <<'KT'
package android.util
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Suppress("UNUSED_PARAMETER")
class AtomicFile(base: File) {
    fun openRead(): FileInputStream = error("Android AtomicFile is outside Unified013 compile-only host scope")
    fun startWrite(): FileOutputStream = error("Android AtomicFile is outside Unified013 compile-only host scope")
    fun finishWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified013 compile-only host scope")
    fun failWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified013 compile-only host scope")
}
KT
kotlinc -jvm-target 17 "$src/backup/RestoreStorageRoots.kt" "$src/backup/RestoreCheckpointVerifier.kt" "$src/backup/RestoreSnapshotStore.kt" "$src/backup/RestoreLiveReadbackVerifier.kt" "$src/backup/RestoreOperationJournal.kt" "$src/backup/RestoreJournalPhase.kt" "$src/backup/RestoreTransactionProtocol.kt" "$scratch/AtomicFile.kt" "$src/backup/RestoreSnapshotReferenceStore.kt" "$src/map/MapUnlinkGuard.kt" "$src/map/MapRemovalTransaction.kt" "$root/scripts/local/Unified013Checks.kt" -include-runtime -d "$scratch/checks.jar"
if [[ "${1:-}" == "--compile-only" ]]; then
    printf '%s\n' 'UNIFIED013 compile-only: PASS; fixture not executed.'
else
    java -jar "$scratch/checks.jar"
fi
