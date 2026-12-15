#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root"/app/src/main/java/dalveter/ai/engine/*.kt "$root/app/src/main/java/ru/dikora/app/data/ai/AiModelFileIntegrity.kt" "$root/scripts/local/IntegratedModelHeaderChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
