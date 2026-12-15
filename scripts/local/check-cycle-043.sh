#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/"{SensitiveTextPolicy,FieldCalculations}.kt "$src/search/"{GlobalSearchRanking,GlobalSearchModels,ExpiringSearchCache,SearchIdentityPolicy}.kt "$root/scripts/local/Cycle043Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
