#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root"/app/src/main/java/dalveter/ai/engine/*.kt "$root"/scripts/integrated/ai/host/*.kt "$root"/scripts/integrated/ai/tests/*.kt -include-runtime -d "$scratch/ai.jar"
java -Djava.awt.headless=true -jar "$scratch/ai.jar"
kotlinc -jvm-target 17 "$root"/app/src/main/java/dalveter/intelligence/*.kt "$root"/scripts/integrated/intelligence/tests/*.kt -include-runtime -d "$scratch/intelligence.jar"
java -jar "$scratch/intelligence.jar"
