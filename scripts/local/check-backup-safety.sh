#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/backup"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Compile the real readback dependencies. The Android journal is outside this
# host scope; this fixture must never be used by a journal write/read scenario.
cat > "$scratch/AtomicFile.kt" <<'KT'
package android.util
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Suppress("UNUSED_PARAMETER")
class AtomicFile(base: File) {
    fun openRead(): FileInputStream = error("Android AtomicFile is outside backup-safety host scope")
    fun startWrite(): FileOutputStream = error("Android AtomicFile is outside backup-safety host scope")
    fun finishWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside backup-safety host scope")
    fun failWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside backup-safety host scope")
}
KT
kotlinc -jvm-target 17 "$src/BackupInputPolicy.kt" "$src/BackupJsonGuard.kt" "$src/RestoreCheckpointVerifier.kt" "$src/RestoreSnapshotStore.kt" "$src/RestoreLiveReadbackVerifier.kt" "$src/RestoreSnapshotReferenceStore.kt" "$src/RestoreOperationJournal.kt" "$src/RestoreStartupPolicy.kt" "$src/RestoreJournalPhase.kt" "$src/RestoreTransactionProtocol.kt" "$src/RestoreStorageRoots.kt" "$scratch/AtomicFile.kt" "$root/scripts/local/BackupSafetyChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
