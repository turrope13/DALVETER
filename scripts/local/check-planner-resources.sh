#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/planner"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/ExpeditionResources.kt")
[[ ! -f "$src/TripResourceProfile.kt" ]] || files+=("$src/TripResourceProfile.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/PlannerResourceChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
