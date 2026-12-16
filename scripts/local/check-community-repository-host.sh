#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 - "$src/community/CommunityStorage.kt" "$scratch/Storage.kt" <<'PY'
import re,sys
from pathlib import Path
m=re.search(r'(?m)^interface CommunityStorage \{\n[\s\S]*?^\}',Path(sys.argv[1]).read_text()); assert m
Path(sys.argv[2]).write_text('package ru.dikora.app.data.community\n'+m.group())
PY
cat > "$scratch/Uri.kt" <<'KT'
package android.net
class Uri private constructor()
KT
cat > "$scratch/Photo.kt" <<'KT'
package ru.dikora.app.data.community
import android.net.Uri
import java.io.File
// Test double only; Android image I/O is not tested here.
class CommunityPhotoStore {
    val deleted=mutableListOf<String>()
    var beforeDelete: () -> Unit = {}
    fun copyFrom(uri:Uri):String=error("unused")
    fun file(name:String)=File(name)
    fun delete(name:String):Boolean {beforeDelete();deleted.add(name);return true}
    fun totalBytes():Long=0
}
KT
kotlinc -jvm-target 17 "$src/backup/RestoreAdmission.kt" "$src/core/SensitiveTextPolicy.kt" "$src/community/"{CommunityModels,CommunityRepository,CommunityTextShare}.kt "$scratch/"*.kt "$root/scripts/local/CommunityRepositoryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
