#!/usr/bin/env bash
# Pure JVM checks only. No Android build, network or user data.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/FieldCalculations.kt" "$src/core/StoredNumbers.kt" "$src/core/LocalTextQuery.kt" "$src/gear/GearCare.kt" "$src/gear/GearModels.kt" "$src/safety/SafetyModels.kt" "$src/safety/SafetyDeadlineStatus.kt" "$src/weather/WeatherModels.kt" "$src/weather/WeatherCachePolicy.kt" "$root/app/src/main/java/dalveter/ai/engine/ChatTools.kt" "$root/scripts/local/MultimoduleChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
