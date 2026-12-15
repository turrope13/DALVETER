#!/usr/bin/env bash
# Standalone debug APK, no release signing, no native AI. Linux x86_64, JDK 17, Python 3.11+.
set -euo pipefail
umask 077
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
tools="$root/scripts/diagnostic"
app="$root/app"
b="$app/build/intermediates"
if [[ $(uname -sm) != "Linux x86_64" ]]; then echo "Linux x86_64 required" >&2; exit 2; fi
gradle --offline --version | grep -Fx 'Gradle 8.9' >/dev/null
javac -version 2>&1 | grep '^javac 17\.' >/dev/null
# Do not resolve Gradle dependencies before checking the locally provisioned tools.
: "${DV_TOOLS_DIR:?Set DV_TOOLS_DIR to the verified offline diagnostic tool directory}"
DV_TOOLS_DIR=$(realpath -e "$DV_TOOLS_DIR")
export DV_TOOLS_DIR
python3 "$tools/offline_inputs.py" tools "$DV_TOOLS_DIR"
mkdir -p "$root/build"
export DV_DIAGNOSTIC
DV_DIAGNOSTIC=$(mktemp -d "$root/build/dalveter.XXXXXX")
out="$DV_DIAGNOSTIC"
echo "Diagnostic directory: $out"
if [[ -n "${DV_TOOLS_DIR:-}" ]]; then
    # Copy only the files in the lock, then verify every byte in inputs.py.
    python3 - "$tools/tools.json" <<'PY'
import os, json, shutil, sys
from pathlib import Path
for name in json.loads(Path(sys.argv[1]).read_text()):
    target = Path(os.environ["DV_DIAGNOSTIC"]) / name
    target.parent.mkdir(exist_ok=True, parents=True)
    shutil.copyfile(Path(os.environ["DV_TOOLS_DIR"]) / name, target)
PY
fi
gradle --offline --no-daemon --no-parallel --max-workers=2 -PdalveterNativeAi=false -I "$tools/resolve.gradle" \
    :app:generateDebugBuildConfig :app:processDebugManifestForPackage :app:mergeDebugAssets \
    :app:mergeDebugNativeLibs :app:validateSigningDebug :app:resolveDalveterDiagnostic
python3 "$tools/inputs.py"
cd "$out"
cp=$(cat cp)
manifest="$b/packaged_manifests/debug/processDebugManifestForPackage/AndroidManifest.xml"
config="$app/build/generated/source/buildConfig/debug/ru/dikora/app/BuildConfig.java"
./aapt2 compile --dir "$app/src/main/res" -o res.zip
overlays=()
while IFS= read -r resource; do
    if [[ -n "$resource" ]]; then overlays+=(-R "$resource"); fi
done < overlays
./aapt2 link -I android-all.jar --min-sdk-version 26 --target-sdk-version 35 \
    --manifest "$manifest" -A "$b/assets/debug/mergeDebugAssets" --auto-add-overlay \
    --extra-packages "$(cat packages)" --java app-r -o resources-app.zip "${overlays[@]}" -R res.zip
mkdir classes
find app-r -name '*.java' -print0 | xargs -0 javac -J-Xmx1g -proc:none -d classes "$config"
compiler=(java -Xmx4200m -cp "$out/kotlin/lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -kotlin-home "$out/kotlin")
mapfile -d '' sources < <(find "$app/src/main/java" -name '*.kt' -print0 | sort -z)
"${compiler[@]}" -jvm-target 17 -Xplugin="$out/compose.jar" -cp "classes:android-all.jar:$cp" "${sources[@]}" -d main.jar
p="$out/ksp"
mkdir -p "$p"/{classes,java,kotlin,resources,cache,schema}
opts=()
for pair in "classOutputDir=$p/classes" "javaOutputDir=$p/java" "kotlinOutputDir=$p/kotlin" \
    "resourceOutputDir=$p/resources" "cachesDir=$p/cache" "projectBaseDir=$app" "kspOutputDir=$p" \
    "apclasspath=$(cat roomcp)" "apoption=room.schemaLocation=$p/schema" incremental=false; do
    opts+=(-P "plugin:com.google.devtools.ksp.symbol-processing:$pair")
done
"${compiler[@]}" -language-version 1.9 -Xplugin="$out/symbol-processing.jar,$out/symbol-processing-api.jar" \
    "${opts[@]}" -cp "main.jar:classes:android-all.jar:$cp" -jvm-target 17 \
    "$app/src/main/java/ru/dikora/app/data/journal/JournalDatabase.kt" -d "$p/classes"
schema=ru.dikora.app.data.journal.JournalDatabase/1.json
cmp "$p/schema/$schema" "$app/schemas/$schema"
find ksp/java -name '*.java' -print0 | xargs -0 javac -proc:none -cp "main.jar:classes:android-all.jar:$cp" -d classes
jar cf app-classes.jar -C classes .
IFS=: read -ra deps <<< "$cp"
java -Xmx3600m -cp r8.jar com.android.tools.r8.D8 --debug --min-api 26 --lib android-all.jar \
    --output dex.zip main.jar app-classes.jar "${deps[@]}"
python3 "$tools/assemble.py"
java -cp apksig.jar "$tools/DebugSign.java" "$out/DALVETER_DEBUG.apk"
./aapt2 dump badging DALVETER_DEBUG.apk > badging.txt
grep -Fx application-debuggable badging.txt
python3 "$root/scripts/local/verify-diagnostic-apk.py" DALVETER_DEBUG.apk
sha256sum DALVETER_DEBUG.apk > DALVETER_DEBUG.sha256
echo "APK: $out/DALVETER_DEBUG.apk"
