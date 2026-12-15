#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/LocalTextQuery.kt" "$src/safety/"{SafetyModels,SafetyRepository,SafetyDeadlineStatus,SafetyPlanOverview,SafetyIntegrity}.kt "$src/knowledge/"{KnowledgeModels,KnowledgeBrowseScope,KnowledgeSearchRanking,KnowledgeReadingQueue,KnowledgeCollectionModels,KnowledgeCollectionBrowse,KnowledgeReferenceAudit}.kt "$root/scripts/local/Cycle032Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
