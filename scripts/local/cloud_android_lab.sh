#!/usr/bin/env bash
set -euo pipefail
project=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
tools="$project/scripts/local/cloud-android-lab"
: "${DALVETER_LAB_ROOT:?Set an absolute, dedicated writable lab directory}"
case "$DALVETER_LAB_ROOT" in /*) ;; *) echo 'DALVETER_LAB_ROOT must be absolute' >&2; exit 2;; esac
mkdir -p "$DALVETER_LAB_ROOT"
lab=$(cd "$DALVETER_LAB_ROOT" && pwd -P)
test "$lab" != "$project" || { echo 'Choose a lab directory outside the source tree' >&2; exit 2; }
case "$lab/" in "$project/"*) echo 'Choose a lab directory outside the source tree' >&2; exit 2;; esac
: "${JAVA_HOME:?Set to a verified JDK 17}" "${ANDROID_HOME:?Set to the verified Android SDK}" "${DALVETER_GRADLE_BIN:?Set to the verified Gradle 8.9 executable}"
test -x "$JAVA_HOME/bin/java"
test -x "$DALVETER_GRADLE_BIN"
test -f "$ANDROID_HOME/platforms/android-35/android.jar"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_USER_HOME="${ANDROID_USER_HOME:-$lab/state/android}"
export DV_ROBOLECTRIC_DIR="${DV_ROBOLECTRIC_DIR:-$lab/state/robolectric}"
gradle="$DALVETER_GRADLE_BIN"
mkdir -p "$ANDROID_USER_HOME" "$lab/state/build-cache" "$lab/logs"
cd "$project"
common=(--offline --no-daemon --max-workers=3 --console=plain -PdalveterNativeAi=false -I gradle/verify-no-packaging.init.gradle)
free_bytes=$(df -PB1 "$lab" | awk 'END {print $4}')
if ((free_bytes > 4 * 1024 * 1024 * 1024)); then
  export DALVETER_LOCAL_BUILD_CACHE="$lab/state/build-cache"
  common+=(--build-cache -I "$tools/local-cache.init.gradle")
else
  common+=(--no-build-cache)
fi

case "${1:-doctor}" in
  compile|check|visual)
    exec 9>"$lab/state/gradle.lock"
    flock -n 9 || { echo 'Another local Android Gradle job is running.' >&2; exit 1; }
    ;;
esac
case "${1:-doctor}" in
doctor)
  printf 'Repository: %s\n' "$(git remote get-url origin)"
  printf 'Exact source: %s\n' "$(git rev-parse HEAD)"
  git status --short -b
  java -version
  "$gradle" --version | grep -E '^Gradle |^Launcher JVM'
  grep -E '^AndroidVersion.ApiLevel|^Pkg.Revision' "$ANDROID_HOME/platforms/android-35/source.properties"
  grep -E '^Pkg.Revision' "$ANDROID_HOME/ndk/26.3.11579264/source.properties"
  command -v kotlinc >/dev/null && kotlinc -version || true
  python3 --version
  git --version
  gh --version | head -1
  if command -v actionlint >/dev/null; then actionlint --version | head -1; fi
  if command -v shellcheck >/dev/null; then shellcheck --version | grep version; fi
  ;;
host)
  test "$#" -eq 1
  python3 research/audit_agent_kit.py
  python3 research/audit_source_registry.py
  python3 research/audit_upstream.py
  python3 -m unittest discover -s scripts/ci -p test_emulator_smoke.py -q
  bash scripts/local/check-navigation.sh
  ;;
compile)
  test "$#" -eq 1
  "$gradle" "${common[@]}" :app:compileDebugKotlin
  ;;
check)
  test "$#" -eq 1
  "$gradle" "${common[@]}" :app:testDebugUnitTest :app:lintDebug --dry-run | tee "$lab/logs/source-only-task-graph.log"
  grep -q '^:app:testDebugUnitTest SKIPPED$' "$lab/logs/source-only-task-graph.log"
  grep -q '^:app:lintDebug SKIPPED$' "$lab/logs/source-only-task-graph.log"
  if grep -Eiq '^:[^ ]*:(assemble[^ ]*|bundle(Debug|Release)(AndroidTest)?|install[^ ]*|sign(Debug|Release)Bundle|package[^ ]*(Apk|Bundle)[^ ]*|package(Debug|Release)(AndroidTest)?)[[:space:]]' "$lab/logs/source-only-task-graph.log"; then
    echo 'Task graph would package or install an APK/AAB' >&2; exit 1
  fi
  "$gradle" "${common[@]}" :app:testDebugUnitTest :app:lintDebug
  ;;
visual)
  test "$#" -eq 1
  export DV_CAPTURE_DIR
  DV_CAPTURE_DIR=$(mktemp -d "$lab/state/visual-035.XXXXXX")
  printf '%s\n' "$DV_CAPTURE_DIR" > "$lab/state/visual-current.txt"
  target=(:app:testDebugUnitTest --tests ru.dikora.app.ui.DalveterLayoutMatrixTest)
  "$gradle" "${common[@]}" -I "$tools/visual.init.gradle" "${target[@]}" --dry-run | tee "$lab/logs/visual-task-graph.log"
  grep -q '^:app:testDebugUnitTest SKIPPED$' "$lab/logs/visual-task-graph.log"
  if grep -Eiq '^:[^ ]*:(assemble[^ ]*|bundle(Debug|Release)(AndroidTest)?|install[^ ]*|sign(Debug|Release)Bundle|package[^ ]*(Apk|Bundle)[^ ]*|package(Debug|Release)(AndroidTest)?)[[:space:]]' "$lab/logs/visual-task-graph.log"; then
    exit 1
  fi
  "$gradle" "${common[@]}" -I "$tools/visual.init.gradle" "${target[@]}"
  ;;
*) echo 'Expected doctor, host, compile, check, or visual. Packaging is unavailable.' >&2; exit 2 ;;
esac
test -z "$(find app/build/outputs -type f \( -iname '*.apk' -o -iname '*.aab' \) -print -quit 2>/dev/null || true)"
