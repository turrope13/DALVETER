#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
kotlinc src/main/kotlin/ru/dalveter/map/*.kt src/test/kotlin/ru/dalveter/map/MapCoreTest.kt -include-runtime -d "$out/tests.jar"
java -jar "$out/tests.jar"
