#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/core/"{HomeEvidencePolicy,HomePriorities,WorkspaceHealth,WorkspaceContext,WorkspaceShortcutPolicy,SmartTasks,LocalStorageUsage,LocalTextQuery,OfflineOverviewPolicy,SensitiveTextPolicy}.kt "$src/ai/"{AiFollowUpPolicy,AiTextPrivacy}.kt "$root/scripts/local/Cycle036Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
