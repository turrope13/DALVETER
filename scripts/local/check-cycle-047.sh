#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data/knowledge"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Extract exact production storage contracts; host fakes implement them without Android.
python3 - "$src/KnowledgeStorage.kt" "$scratch/Contracts.kt" <<'PY'
import sys
from pathlib import Path
s=Path(sys.argv[1]).read_text()
a=s.index('interface KnowledgeCatalogStorage {')
b=s.index('/** Reads only',a)
Path(sys.argv[2]).write_text('package ru.dikora.app.data.knowledge\n'+s[a:b])
PY
kotlinc -jvm-target 17 "$root/app/src/main/java/ru/dikora/app/data/core/LocalTextQuery.kt" "$src/"{KnowledgeCatalogValidation,KnowledgeRepository,KnowledgeArticleOrder,KnowledgeModels,KnowledgeBrowseScope,KnowledgeSearchRanking,KnowledgeReadingQueue,KnowledgeIdentifier,KnowledgeCollectionBrowse,KnowledgeCollectionModels}.kt "$scratch/Contracts.kt" "$root/scripts/local/Cycle047KnowledgeChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar" ru.dikora.app.data.knowledge.Cycle047KnowledgeChecksKt
