#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Minimal test boundary only, not Android runtime.
cat > "$scratch/Android.kt" <<'KT'
package android.content
abstract class Context {
    open val applicationContext: Context get() = this
    abstract fun getSharedPreferences(name:String, mode:Int): SharedPreferences
    companion object { const val MODE_PRIVATE = 0 }
}
interface SharedPreferences {
    val all: Map<String,*>
    fun edit(): Editor
    interface Editor { fun putString(key:String,value:String?):Editor; fun commit():Boolean }
}
KT
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/core/WorkspaceShortcutPolicy.kt" "$src/core/WorkspaceShortcuts.kt" "$src/backup/RestoreAdmission.kt" "$src/backup/RestoreWriteBarrier.kt" "$scratch/Android.kt" "$root/scripts/local/Cycle036WorkspaceStoreChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" ru.dikora.app.data.core.Cycle036WorkspaceStoreChecksKt
