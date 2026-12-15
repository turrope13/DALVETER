#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root/app/src/main/java/ru/dikora/app/data/armory/ArmoryVisibility.kt" "$root/scripts/local/ArmoryVisibilityChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
