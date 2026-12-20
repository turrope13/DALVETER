#!/usr/bin/env bash
# DALVETER: conservative first verification after executor reset, Linux shell.
# Keep this script outside the pinned clean diagnostic checkout.
set -euo pipefail

fail() { printf 'BLOCKED: %s\n' "$*" >&2; exit 1; }
usage() {
  printf '%s\n' 'Usage: dalveter-recovery-preflight.sh CHECKOUT [--run]' \
    'Trusted local inputs: JAVA_HOME ANDROID_HOME DV_GRADLE_HOME DV_GRADLE_ZIP GRADLE_USER_HOME DV_ROBOLECTRIC_DIR.' \
    'No downloader, installer, packaging task, tracked-source edit, or remote workflow launch. Offline flags are not a network sandbox.'
}
if [[ ${1:-} == --help ]]; then usage; exit 0; fi
if (( $# < 1 || $# > 2 )); then usage >&2; exit 2; fi
mode=${2:---check}
[[ $mode == --run || $mode == --check ]] || fail 'unknown option'
path=$(cd -- "$1" && pwd -P) || fail 'checkout unavailable'
expected_commit=d955c7f34f3ab13eed70a466cac9f8dd064603ad
expected_tree=3d172ef49f6916f478317987987176a4996eac6e
for exe in git python3 grep cmp; do command -v "$exe" >/dev/null || fail "missing $exe"; done
[[ $(git -C "$path" rev-parse --show-toplevel) == "$path" ]] || fail 'pass checkout root'
[[ $(git -C "$path" rev-parse HEAD) == "$expected_commit" ]] || fail 'unexpected commit'
[[ $(git -C "$path" rev-parse 'HEAD^{tree}') == "$expected_tree" ]] || fail 'unexpected tree'
clean_checkout() {
  [[ $(git -C "$path" rev-parse HEAD) == "$expected_commit" ]] || fail 'checkout moved'
  changes=$(git --no-optional-locks -C "$path" status --porcelain=v1 --untracked-files=all) || fail 'cannot verify checkout cleanliness'
  [[ -z $changes ]] || fail 'dirty checkout; preserve it and create a separate worktree'
}
clean_checkout
for variable in JAVA_HOME ANDROID_HOME DV_GRADLE_HOME GRADLE_USER_HOME DV_ROBOLECTRIC_DIR; do
  [[ ${!variable:-} == /* && -d ${!variable} ]] || fail "$variable must be an existing absolute directory"
done
if [[ -n ${ANDROID_SDK_ROOT:-} ]]; then
  [[ $(cd -- "$ANDROID_SDK_ROOT" && pwd -P) == "$(cd -- "$ANDROID_HOME" && pwd -P)" ]] || fail 'ANDROID_SDK_ROOT disagrees with ANDROID_HOME'
fi
[[ -x $JAVA_HOME/bin/java && -x $JAVA_HOME/bin/javac && -r $JAVA_HOME/release ]] || fail 'full JDK 17 required'
grep -Eq '^JAVA_VERSION="17([.+-]|")' "$JAVA_HOME/release" || fail 'JDK major must be 17'
[[ -r $ANDROID_HOME/platforms/android-35/android.jar && -x $ANDROID_HOME/build-tools/34.0.0/aapt2 ]] || fail 'need Android SDK 35 and Build Tools 34.0.0'
[[ -x $DV_GRADLE_HOME/bin/gradle && -r $DV_GRADLE_HOME/lib/gradle-launcher-8.9.jar ]] || fail 'need a verified extracted Gradle 8.9 distribution'
[[ ${DV_GRADLE_ZIP:-} == /* && -f $DV_GRADLE_ZIP && ! -L $DV_GRADLE_ZIP ]] || fail 'pass the verified official Gradle ZIP in DV_GRADLE_ZIP'
[[ ! -e $GRADLE_USER_HOME/gradle.properties && ! -L $GRADLE_USER_HOME/gradle.properties ]] || fail 'use isolated Gradle home without a global gradle.properties'
for root in "$GRADLE_USER_HOME" "$DV_GRADLE_HOME"; do
  [[ ! -e $root/init.gradle && ! -L $root/init.gradle && ! -e $root/init.gradle.kts && ! -L $root/init.gradle.kts ]] || fail 'unexpected Gradle init script'
  init="$root/init.d"
  [[ ! -L $init ]] || fail 'unexpected symlink for Gradle init.d'
  if [[ -e $init ]]; then
    [[ -d $init && -r $init && -x $init ]] || fail 'unreadable Gradle init.d'
    shopt -s nullglob dotglob
    for entry in "$init"/*; do
      if [[ $root == "$DV_GRADLE_HOME" && $entry == "$init/readme.txt" && -f $entry && ! -L $entry ]] &&
        cmp -s "$entry" <(printf '%s\n' 'You can add .gradle (e.g. test.gradle) init scripts to this directory. Each one is executed at the start of the build.'); then
        continue
      fi
      fail 'unknown Gradle init.d entry'
    done
    shopt -u nullglob dotglob
  fi
done
[[ -d $GRADLE_USER_HOME/caches/modules-2 ]] || fail 'missing prefilled Gradle dependency cache'
python3 "$path/scripts/diagnostic/offline_inputs.py" robolectric "$DV_ROBOLECTRIC_DIR"
printf 'PRECHECK: local inputs present for %s; archive and Android execution not yet verified.\n' "$expected_commit"
if [[ $mode == --check ]]; then exit 0; fi
command -v flock >/dev/null || fail 'flock is required before starting Gradle'
# Every local DALVETER Gradle run should use this same lock. Not a cross-host lock.
exec 9>>"$HOME/.dalveter-gradle.lock"
flock -n 9 || fail 'another DALVETER Gradle run holds the local lock'
cd -- "$path"
clean_checkout
ignored=$(git --no-optional-locks ls-files --others --ignored --exclude-standard --directory) || fail 'cannot verify ignored paths'
[[ -z $ignored ]] || fail 'use a new disposable worktree with no local.properties, outputs or other ignored inputs'
for var in JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS _JAVA_OPTIONS JAVA_OPTS GRADLE_OPTS CLASSPATH; do
  [[ -z ${!var:-} ]] || fail "external JVM setting present: $var"
done
while IFS= read -r name; do
  [[ $name != ORG_GRADLE_PROJECT_* ]] || fail 'external Gradle project property present'
done < <(compgen -e)
python3 - "$DV_GRADLE_ZIP" "$DV_GRADLE_HOME" <<'PY'
import hashlib
from pathlib import Path, PurePosixPath
import sys
import zipfile

archive, root = map(Path, sys.argv[1:])
with archive.open("rb") as stream:
    actual = hashlib.file_digest(stream, "sha256").hexdigest()
expected = "d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab"
if actual != expected:
    raise SystemExit("BLOCKED: unexpected Gradle distribution SHA-256")
with zipfile.ZipFile(archive) as z:
    expected_files = set()
    for entry in z.infolist():
        if entry.is_dir():
            continue
        name = PurePosixPath(entry.filename)
        if name.parts[0] != "gradle-8.9" or ".." in name.parts:
            raise SystemExit("BLOCKED: unexpected Gradle archive entry")
        dest = root.joinpath(*name.parts[1:])
        if not dest.is_file() or dest.is_symlink() or not dest.resolve().is_relative_to(root.resolve()):
            raise SystemExit("BLOCKED: Gradle extraction is incomplete or linked")
        with z.open(entry) as packed, dest.open("rb") as installed:
            if hashlib.file_digest(packed, "sha256").digest() != hashlib.file_digest(installed, "sha256").digest():
                raise SystemExit("BLOCKED: Gradle extraction differs from official archive")
        expected_files.add(dest.relative_to(root))
    observed = set()
    for file in root.rglob("*"):
        if file.is_symlink():
            raise SystemExit("BLOCKED: unexpected Gradle distribution link")
        if file.is_file():
            observed.add(file.relative_to(root))
    if observed != expected_files:
        raise SystemExit("BLOCKED: unexpected files in Gradle distribution")
PY
java_version=$("$JAVA_HOME/bin/java" -XshowSettings:properties -version 2>&1) || fail 'cannot start JDK'
grep -Eq '^[[:space:]]*java\.specification\.version = 17[[:space:]]*
args=(--offline --no-daemon --no-build-cache --no-configuration-cache --max-workers=1
      -Dorg.gradle.java.home="$JAVA_HOME" -PdalveterNativeAi=false
      -I gradle/verify-no-packaging.init.gradle :app:testDebugUnitTest
      --tests ru.dikora.app.ui.StarterBasemapOverviewUiTest --rerun)
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" --dry-run
status=0
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" || status=$?
clean_checkout
python3 - "$status" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

exited = int(sys.argv[1])
cls = "ru.dikora.app.ui.StarterBasemapOverviewUiTest"
methods = {"firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn", "firstOpenInNativeGraphicsAtSameViewport"}
xml = Path("app/build/test-results/testDebugUnitTest") / f"TEST-{cls}.xml"
if not xml.is_file():
    raise SystemExit(f"NOT RUN: no selected JUnit XML, Gradle exit {exited}")
tests = ET.parse(xml).getroot().findall("testcase")
names = {case.get("name") for case in tests}
if (exited or len(tests) != 2 or names != methods or
    any(case.get("classname") != cls or any(case.find(tag) is not None for tag in ("failure", "error", "skipped")) for case in tests)):
    raise SystemExit(f"NOT PASS: selected XML incomplete or failed; Gradle exit {exited}; inspect test log")
if any(Path("app/build").rglob("*.apk")) or any(Path("app/build").rglob("*.aab")):
    raise SystemExit("NOT PASS: unexpected package under app/build")
print("PASS: both selected map tests passed; not full regression or Android device acceptance.")
PY
 <<<"$java_version" || fail 'running Java is not JDK 17'
javac_version=$("$JAVA_HOME/bin/javac" -version 2>&1) || fail 'cannot start javac'
grep -Eq '^javac 17([.+-]|$)' <<<"$javac_version" || fail 'running javac is not version 17'
"$JAVA_HOME/bin/java" -version
printf '%s\n' "$javac_version"
gradle_version=$("$DV_GRADLE_HOME/bin/gradle" --version) || fail 'cannot start Gradle'
grep -Eq '^Gradle 8\.9[[:space:]]*
args=(--offline --no-daemon --no-build-cache --no-configuration-cache --max-workers=1
      -Dorg.gradle.java.home="$JAVA_HOME" -PdalveterNativeAi=false
      -I gradle/verify-no-packaging.init.gradle :app:testDebugUnitTest
      --tests ru.dikora.app.ui.StarterBasemapOverviewUiTest --rerun)
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" --dry-run
status=0
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" || status=$?
clean_checkout
python3 - "$status" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

exited = int(sys.argv[1])
cls = "ru.dikora.app.ui.StarterBasemapOverviewUiTest"
methods = {"firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn", "firstOpenInNativeGraphicsAtSameViewport"}
xml = Path("app/build/test-results/testDebugUnitTest") / f"TEST-{cls}.xml"
if not xml.is_file():
    raise SystemExit(f"NOT RUN: no selected JUnit XML, Gradle exit {exited}")
tests = ET.parse(xml).getroot().findall("testcase")
names = {case.get("name") for case in tests}
if (exited or len(tests) != 2 or names != methods or
    any(case.get("classname") != cls or any(case.find(tag) is not None for tag in ("failure", "error", "skipped")) for case in tests)):
    raise SystemExit(f"NOT PASS: selected XML incomplete or failed; Gradle exit {exited}; inspect test log")
if any(Path("app/build").rglob("*.apk")) or any(Path("app/build").rglob("*.aab")):
    raise SystemExit("NOT PASS: unexpected package under app/build")
print("PASS: both selected map tests passed; not full regression or Android device acceptance.")
PY
 <<<"$gradle_version" || fail 'running Gradle is not version 8.9'
printf '%s\n' "$gradle_version"
args=(--offline --no-daemon --no-build-cache --no-configuration-cache --max-workers=1
      -Dorg.gradle.java.home="$JAVA_HOME" -PdalveterNativeAi=false
      -I gradle/verify-no-packaging.init.gradle :app:testDebugUnitTest
      --tests ru.dikora.app.ui.StarterBasemapOverviewUiTest --rerun)
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" --dry-run
status=0
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" || status=$?
clean_checkout
python3 - "$status" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

exited = int(sys.argv[1])
cls = "ru.dikora.app.ui.StarterBasemapOverviewUiTest"
methods = {"firstOpenShowsBundledGeographyWithoutPersistingNetworkOptIn", "firstOpenInNativeGraphicsAtSameViewport"}
xml = Path("app/build/test-results/testDebugUnitTest") / f"TEST-{cls}.xml"
if not xml.is_file():
    raise SystemExit(f"NOT RUN: no selected JUnit XML, Gradle exit {exited}")
tests = ET.parse(xml).getroot().findall("testcase")
names = {case.get("name") for case in tests}
if (exited or len(tests) != 2 or names != methods or
    any(case.get("classname") != cls or any(case.find(tag) is not None for tag in ("failure", "error", "skipped")) for case in tests)):
    raise SystemExit(f"NOT PASS: selected XML incomplete or failed; Gradle exit {exited}; inspect test log")
if any(Path("app/build").rglob("*.apk")) or any(Path("app/build").rglob("*.aab")):
    raise SystemExit("NOT PASS: unexpected package under app/build")
print("PASS: both selected map tests passed; not full regression or Android device acceptance.")
PY
