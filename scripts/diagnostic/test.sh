#!/usr/bin/env bash
# Use the same resources, manifest and compiled classes as the debug package.
set -euo pipefail
umask 077
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
export DV_DIAGNOSTIC
DV_DIAGNOSTIC=$(realpath "${1:?Supply the diagnostic directory from build.sh}")
out="$DV_DIAGNOSTIC"
[[ "$out" == "$root"/build/dalveter.* && -f "$out/app-classes.jar" ]]
tools="$root/scripts/diagnostic"
: "${DV_ROBOLECTRIC_DIR:?Set DV_ROBOLECTRIC_DIR to the verified local SDK JAR directory}"
DV_ROBOLECTRIC_DIR=$(realpath -e "$DV_ROBOLECTRIC_DIR")
export DV_ROBOLECTRIC_DIR
python3 "$tools/offline_inputs.py" robolectric "$DV_ROBOLECTRIC_DIR"
gradle --offline --no-daemon --no-parallel --max-workers=2 -PdalveterNativeAi=false -I "$tools/resolve.gradle" :app:resolveDalveterTests
cd "$root/app"
run=$(mktemp -d "$out/tests.XXXXXX")
echo "Test output: $run"
mkdir -p "$run/com/android/tools" "$run/previews"
cat > "$run/com/android/tools/test_config.properties" <<PROPS
android_merged_manifest=$PWD/build/intermediates/packaged_manifests/debug/processDebugManifestForPackage/AndroidManifest.xml
android_merged_resources=$PWD/src/main/res
android_merged_assets=$PWD/src/main/assets
android_resource_apk=$out/resources-app.zip
android_custom_package=ru.dikora.app
PROPS
python3 - "$run" <<'PY'
from pathlib import Path
import os, sys, zipfile
run = Path(sys.argv[1])
# The diagnostic build supplies main.jar and app-classes.jar directly.
# Do not mix in stale or nonexistent output from an earlier AGP compilation.
agp_self = Path.cwd() / "build/intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar"
jars = []
for i, path in enumerate((run.parent / "tests.txt").read_text().splitlines()):
    if Path(path) == agp_self:
        continue
    if not Path(path).is_file():
        raise FileNotFoundError(path)
    if path.endswith(".jar"):
        jars.append(path)
    elif path.endswith(".aar"):
        with zipfile.ZipFile(path) as aar:
            for j, name in enumerate(aar.namelist()):
                if name == "classes.jar" or (name.startswith("libs/") and name.endswith(".jar")):
                    dest = run / f"test-{i}-{j}.jar"
                    dest.write_bytes(aar.read(name))
                    jars.append(str(dest))
    else:
        raise ValueError(path)
(run / "cp").write_text(os.pathsep.join(jars))
PY
cp="$out/main.jar:$out/app-classes.jar:src/test/resources:$(cat "$run/cp"):$out/android-all.jar"
mapfile -d '' sources < <(find src/test/java -name '*.kt' -print0 | sort -z)
java -Xmx3600m -cp "$out/kotlin/lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -kotlin-home "$out/kotlin" \
    -Xfriend-paths="$out/main.jar" -Xplugin="$out/compose.jar" -cp "$cp" -jvm-target 17 "${sources[@]}" -d "$run/test.jar"
jar tf "$run/test.jar" | grep 'Test.class$' | grep -v '\$' | sed 's|/|.|g;s/\.class$//' > "$run/classes.txt"
javac -proc:none -cp "$cp" -d "$run" "$tools/Runner.java"
java -Ddalveter.previewDir="$run/previews" -Xmx2900m -Drobolectric.offline=true "-Drobolectric.dependency.dir=$DV_ROBOLECTRIC_DIR" \
    -cp "$run:$run/test.jar:$cp" Runner "$run/classes.txt" | tee "$run/results.log"
