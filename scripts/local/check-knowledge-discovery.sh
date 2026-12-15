#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/knowledge"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
files=("$src/KnowledgeModels.kt" "$src/KnowledgeSearchRanking.kt" "$src/KnowledgeBrowseScope.kt")
[[ ! -f "$src/KnowledgeDiscovery.kt" ]] || files+=("$src/KnowledgeDiscovery.kt")
kotlinc -jvm-target 17 "${files[@]}" "$root/scripts/local/KnowledgeDiscoveryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
