#!/usr/bin/env bash
# DALVETER: conservative first verification after executor reset, Linux shell.
# Keep this script outside the pinned clean diagnostic checkout.
set -euo pipefail

fail() { printf 'BLOCKED: %s\n' "$*" >&2; exit 1; }
usage() {
  printf '%s\n' 'Usage: dalveter-recovery-preflight.sh CHECKOUT [--run]' \
    'Trusted local inputs: JAVA_HOME ANDROID_HOME DV_GRADLE_HOME GRADLE_USER_HOME DV_ROBOLECTRIC_DIR.' \
    'No downloads, SDK changes, packaging, Git writes, or remote workflow launches.'
}
if [[ ${1:-} == --help ]]; then usage; exit 0; fi
if (( $# < 1 || $# > 2 )); then usage >&2; exit 2; fi
mode=${2:---check}
[[ $mode == --run || $mode == --check ]] || fail 'unknown option'
path=$(cd -- "$1" && pwd -P) || fail 'checkout unavailable'
expected_commit=d955c7f34f3ab13eed70a466cac9f8dd064603ad
expected_tree=3d172ef49f6916f478317987987176a4996eac6e
for exe in git python3 grep; do command -v "$exe" >/dev/null || fail "missing $exe"; done
[[ $(git -C "$path" rev-parse --show-toplevel) == "$path" ]] || fail 'pass checkout root'
[[ $(git -C "$path" rev-parse HEAD) == "$expected_commit" ]] || fail 'unexpected commit'
[[ $(git -C "$path" rev-parse 'HEAD^{tree}') == "$expected_tree" ]] || fail 'unexpected tree'
changes=$(git -C "$path" status --porcelain=v1 --untracked-files=all) || fail 'cannot verify checkout cleanliness'
[[ -z $changes ]] || fail 'dirty checkout; preserve it and create a separate worktree'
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
for root in "$GRADLE_USER_HOME" "$DV_GRADLE_HOME"; do
  [[ ! -e $root/init.gradle && ! -L $root/init.gradle && ! -e $root/init.gradle.kts && ! -L $root/init.gradle.kts ]] || fail 'unexpected Gradle init script'
  if [[ -d $root/init.d ]] && compgen -G "$root/init.d/*" >/dev/null; then fail 'unexpected Gradle init.d contents'; fi
done
[[ -d $GRADLE_USER_HOME/caches/modules-2 ]] || fail 'missing prefilled Gradle dependency cache'
python3 "$path/scripts/diagnostic/offline_inputs.py" robolectric "$DV_ROBOLECTRIC_DIR"
printf 'READY FOR OFFLINE PREFLIGHT (not a test result): %s\n' "$expected_commit"
if [[ $mode == --check ]]; then exit 0; fi
command -v flock >/dev/null || fail 'flock is required before starting Gradle'
# Every local DALVETER Gradle run should use this same lock. Not a cross-host lock.
exec 9>>"$HOME/.dalveter-gradle.lock"
flock -n 9 || fail 'another DALVETER Gradle run holds the local lock'
cd -- "$path"
[[ ! -e app/build/test-results/testDebugUnitTest ]] || fail 'existing test XML; use a new disposable worktree rather than confusing runs'
args=(--offline --no-daemon --max-workers=1 -PdalveterNativeAi=false
      -I gradle/verify-no-packaging.init.gradle :app:testDebugUnitTest
      --tests ru.dikora.app.ui.StarterBasemapOverviewUiTest)
"$DV_GRADLE_HOME/bin/gradle" "${args[@]}" --dry-run
if "$DV_GRADLE_HOME/bin/gradle" "${args[@]}"; then
  printf '%s\n' 'Gradle returned 0; verify both new map selectors in the JUnit XML before marking PASS.'
else
  rc=$?
  printf 'Gradle exit %s; distinguish toolchain failure from JUnit failure.\n' "$rc" >&2
  exit "$rc"
fi
