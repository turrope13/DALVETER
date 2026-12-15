#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/ai/AiTextPrivacy.kt" "$src/search/GlobalSearchModels.kt" "$src/search/GlobalSearchRanking.kt" "$src/community/CommunityModels.kt" "$src/community/CommunityTextShare.kt")
[[ ! -f "$src/core/SensitiveTextPolicy.kt" ]] || files+=("$src/core/SensitiveTextPolicy.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/PrivacySearchChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
