#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/knowledge"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/"{KnowledgeModels,KnowledgeSearchRanking,KnowledgeBrowseScope,KnowledgeDiscovery}.kt "$root/scripts/local/KnowledgeTypoDistanceChecks.kt" "$root/scripts/local/KnowledgeDiscoveryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar" ru.dikora.app.data.knowledge.KnowledgeTypoDistanceChecksKt
java -cp "$scratch/checks.jar" ru.dikora.app.data.knowledge.KnowledgeDiscoveryChecksKt
