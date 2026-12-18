#!/usr/bin/env bash
# Pure local Gear inventory analytics, no Android build.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
gear="$root/app/src/main/java/ru/dikora/app/data/gear"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$gear/../core/LocalTextQuery.kt" "$gear/GearModels.kt" "$gear/GearCare.kt" "$gear/../core/StoredNumbers.kt" "$gear/GearInventoryAnalytics.kt" "$root/scripts/local/GearInventoryAnalyticsChecks.kt" -include-runtime -d "$scratch/gear-inventory.jar"
java -jar "$scratch/gear-inventory.jar"
