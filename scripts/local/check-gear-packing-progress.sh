#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/core/StoredNumbers.kt" "$src/gear/GearModels.kt" "$src/gear/GearCare.kt" "$src/gear/GearPackCalculator.kt" "$src/gear/GearPackingProgress.kt" "$root/scripts/local/GearPackingProgressChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
