#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Compile the real backup readback dependencies. Unified011 does not exercise the
# Android journal; fail if a host fixture ever enters its platform write/read API.
cat > "$scratch/AtomicFile.kt" <<'KT'
package android.util
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Suppress("UNUSED_PARAMETER")
class AtomicFile(base: File) {
    fun openRead(): FileInputStream = error("Android AtomicFile is outside Unified011 host scope")
    fun startWrite(): FileOutputStream = error("Android AtomicFile is outside Unified011 host scope")
    fun finishWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified011 host scope")
    fun failWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified011 host scope")
}
KT
kotlinc -jvm-target 17 "$src/weather/WeatherModels.kt" "$src/weather/WeatherCachePolicy.kt" "$src/weather/MetForecastAdapter.kt" "$src/weather/MetResponsePolicy.kt" "$src/backup/RestoreAdmission.kt" "$src/weather/MetRetryStore.kt" "$src/weather/MetHttpsTransport.kt" "$src/weather/MetJsonDocument.kt" "$src/weather/MetRequestSession.kt" "$src/map/MapsforgePrefix.kt" "$src/map/MapOrphanRecovery.kt" "$src/backup/RestoreSnapshotStore.kt" "$src/backup/RestoreLiveReadbackVerifier.kt" "$src/backup/RestoreSnapshotReferenceStore.kt" "$src/backup/RestoreOperationJournal.kt" "$src/backup/RestoreStartupPolicy.kt" "$src/backup/RestoreJournalPhase.kt" "$src/backup/RestoreTransactionProtocol.kt" "$scratch/AtomicFile.kt" "$src/backup/RestoreStorageRoots.kt" "$src/backup/RestoreCheckpointVerifier.kt" "$root/scripts/local/Unified011Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
