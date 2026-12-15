#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
src="$root/app/src/main/java/ru/dikora/app/data"
python3 "$root/scripts/local/extract-ai-host-models.py" "$src/ai" "$scratch/AiHostModels.kt"
python3 "$root/scripts/local/extract-journal-models.py" "$src/journal/JournalDatabase.kt" "$scratch/JournalHostModels.kt"
files=(AiSourceSelection AiForecastContext AiModels AiFollowUpPolicy AiTopicRouting AiStemmer AiSearchEngine AiDialogueEngine AiDialogueContext AiDomainSpecialists AiLocalEngine CrossDomainAnalyticsEngine AiTextPrivacy)
for i in "${!files[@]}"; do files[$i]="$src/ai/${files[$i]}.kt"; done
if [[ -f "$src/ai/AiKnowledgeEvidence.kt" ]]; then files+=("$src/ai/AiKnowledgeEvidence.kt"); fi
files+=("$src/knowledge/KnowledgeCatalogueOverview.kt")
kotlinc -jvm-target 17 "$root"/app/src/main/java/dalveter/ai/engine/{KnowledgeIndex,EngineContracts,ModelCatalog,ModelRouter}.kt "$root"/app/src/main/java/dalveter/intelligence/{Intelligence,Discovery}.kt "$src/ai/IntegratedKnowledgeLookup.kt" "${files[@]}" "$src/weather/"{WeatherModels,WeatherCachePolicy,WeatherMutationGuard}.kt "$src/core/SensitiveTextPolicy.kt" "$src/knowledge/KnowledgeModels.kt" "$src/knowledge/KnowledgeBrowseScope.kt" "$src/knowledge/KnowledgeSearchRanking.kt" "$scratch/AiHostModels.kt" "$scratch/JournalHostModels.kt" "$root/scripts/local/AiEvidenceChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
