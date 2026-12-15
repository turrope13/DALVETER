#!/usr/bin/env bash
# Only builds on a provisioned local Linux host. No signing, publishing or GitHub.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
mode=${1:-debug}; shift || true
case "$mode" in
 debug) flag=false;;
 native) flag=true;;
 *) echo 'Usage: build-android.sh [debug|native] [--offline] [--assemble-only]' >&2; exit 64;;
esac
assemble_only=false
for arg in "$@"; do
    case "$arg" in
        --offline) ;;
        --assemble-only) assemble_only=true;;
        *) echo 'Only --offline and --assemble-only are accepted' >&2; exit 64;;
    esac
done
python3 scripts/local/android-preflight.py --mode "$mode"
# The wrapper distribution URL can redirect to a disallowed host.
gradle_bin=$(command -v gradle || true)
if [[ -z "$gradle_bin" ]]; then
    for candidate in "${GRADLE_USER_HOME:-$HOME/.gradle}"/wrapper/dists/gradle-8.9-bin/*/gradle-8.9/bin/gradle; do
        if [[ -x "$candidate" ]]; then gradle_bin="$candidate"; break; fi
    done
fi
if [[ -z "$gradle_bin" ]] || ! "$gradle_bin" --offline --version | grep -Fx 'Gradle 8.9' >/dev/null; then
    echo 'Установите проверенный Gradle 8.9 локально. Автозагрузка дистрибутива отключена.' >&2
    exit 2
fi
# Assembly and Lint do not need the Robolectric runtime SDK JARs.
# Full mode fails before Gradle if the test inputs are missing/corrupt.
tasks=(:app:assembleDebug)
if [[ "$assemble_only" == false ]]; then
    : "${DV_ROBOLECTRIC_DIR:?Set DV_ROBOLECTRIC_DIR to the local Robolectric SDK JAR directory, or use --assemble-only}"
    DV_ROBOLECTRIC_DIR=$(realpath -e "$DV_ROBOLECTRIC_DIR")
    export DV_ROBOLECTRIC_DIR
    python3 scripts/diagnostic/offline_inputs.py robolectric "$DV_ROBOLECTRIC_DIR"
    tasks+=(:app:testDebugUnitTest :app:lintDebug)
fi
"$gradle_bin" --offline --no-daemon --no-parallel --max-workers=2 "-PdalveterNativeAi=$flag" "${tasks[@]}"
