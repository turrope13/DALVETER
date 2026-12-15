#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/gear"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/../core/LocalTextQuery.kt" "$src/GearModels.kt" "$src/GearCare.kt" "$src/../core/StoredNumbers.kt" "$src/GearPackCalculator.kt")
[[ ! -f "$src/GearReview.kt" ]] || files+=("$src/GearReview.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/GearReviewChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
