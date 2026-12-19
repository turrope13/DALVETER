#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Host-only Android journal fixture; no journal operation is executed here.
cat > "$scratch/AtomicFile.kt" <<'KT'
package android.util
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Suppress("UNUSED_PARAMETER")
class AtomicFile(base: File) {
    fun openRead(): FileInputStream = error("Android AtomicFile is outside Unified010 host scope")
    fun startWrite(): FileOutputStream = error("Android AtomicFile is outside Unified010 host scope")
    fun finishWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified010 host scope")
    fun failWrite(stream: FileOutputStream): Unit = error("Android AtomicFile is outside Unified010 host scope")
}
KT
kotlinc -jvm-target 17 "$src/weather/WeatherModels.kt" "$src/weather/WeatherCachePolicy.kt" "$src/weather/MetForecastAdapter.kt" "$src/weather/MetHttpsTransport.kt" "$src/weather/MetJsonDocument.kt" "$src/map/MapsforgePrefix.kt" "$src/backup/RestoreSnapshotStore.kt" "$src/backup/RestoreLiveReadbackVerifier.kt" "$src/backup/RestoreSnapshotReferenceStore.kt" "$src/backup/RestoreOperationJournal.kt" "$src/backup/RestoreStartupPolicy.kt" "$src/backup/RestoreJournalPhase.kt" "$src/backup/RestoreTransactionProtocol.kt" "$src/backup/RestoreStorageRoots.kt" "$src/backup/RestoreCheckpointVerifier.kt" "$scratch/AtomicFile.kt" "$root/scripts/local/Unified010Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
