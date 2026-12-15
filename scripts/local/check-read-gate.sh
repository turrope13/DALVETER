#!/usr/bin/env bash
# Synthetic data only. Independent JVM regression; no Android build.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root/app/src/main/java/dalveter/ai/engine/ChatTools.kt" "$root/scripts/local/ReadGateChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
