#!/usr/bin/env bash
# From the repository root. Set GRADLE_BIN to reuse a verified local Gradle 8.9.
set -eu
common=(--no-parallel --max-workers=1 -Dorg.gradle.jvmargs=-Xmx5g
  -PdalveterNativeAi=false -Pkotlin.compiler.execution.strategy=in-process
  -I gradle/verify-no-packaging.init.gradle)
if [[ ${PROFILE:-next} == next ]]; then
  common+=(-PdalveterReleaseV1=true -PdalveterReleaseNext=true)
elif [[ $PROFILE != full ]]; then
  echo 'Expected PROFILE=next or PROFILE=full' >&2
  exit 2
fi
case "${1:-}" in
  six|related|visual)
    export REFERENCE_CASES="$PWD/scripts/quality/reference-$1.txt"
    if [[ -n ${REFERENCE_CAPTURES:-} ]]; then mkdir -p "$REFERENCE_CAPTURES"; fi
    args=(-I scripts/quality/reference.init.gradle :app:testDebugUnitTest)
    while read -r name; do args+=(--tests "$name"); done < "$REFERENCE_CASES"
    ;;
  lint) args=(:app:lintDebug) ;;
  *) echo 'Usage: bash scripts/quality/reference-check.sh six|related|visual|lint' >&2; exit 2 ;;
esac
runner=(bash gradlew)
if [[ -n ${GRADLE_BIN:-} ]]; then runner=("$GRADLE_BIN"); fi
"${runner[@]}" "${common[@]}" "${args[@]}"
