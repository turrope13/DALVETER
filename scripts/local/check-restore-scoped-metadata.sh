#!/usr/bin/env bash
# JVM-only checks for the experimental scoped metadata codec.
# This does not admit, perform, or enable a restore and creates no Android package.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
command -v kotlinc >/dev/null
command -v java >/dev/null
gradle_home=${GRADLE_USER_HOME:-"$HOME/.gradle"}
junit=$(find "$gradle_home/wrapper/dists" -type f -name 'junit-4.13.2.jar' -print -quit 2>/dev/null || true)
hamcrest=$(find "$gradle_home/wrapper/dists" -type f -name 'hamcrest-core-1.3.jar' -print -quit 2>/dev/null || true)
if [[ -z "$junit" || -z "$hamcrest" ]]; then
    echo 'JUnit 4.13.2 and Hamcrest 1.3 are required in the cached Gradle distribution.' >&2
    exit 2
fi
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 -cp "$junit:$hamcrest" \
    "$root/app/src/main/java/ru/dikora/app/data/backup/RestoreScopedOperationMetadata.kt" \
    "$root/app/src/test/java/ru/dikora/app/data/backup/RestoreScopedOperationMetadataTest.kt" \
    -include-runtime -d "$scratch/scoped-metadata-tests.jar"
java -cp "$scratch/scoped-metadata-tests.jar:$junit:$hamcrest" \
    org.junit.runner.JUnitCore ru.dikora.app.data.backup.RestoreScopedOperationMetadataTest
