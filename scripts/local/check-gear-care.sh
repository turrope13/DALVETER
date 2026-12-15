#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/core/LocalTextQuery.kt" "$src/gear/GearModels.kt" "$src/gear/GearPackCalculator.kt" "$src/core/StoredNumbers.kt")
[[ ! -f "$src/gear/GearCare.kt" ]] || files+=("$src/gear/GearCare.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/GearCareChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
