#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
python3 - "$src/knowledge/KnowledgeCollectionStorage.kt" "$scratch/CollectionContract.kt" <<'PY'
import re,sys
from pathlib import Path
s=Path(sys.argv[1]).read_text()
m=re.search(r'(?m)^interface KnowledgeCollectionStorage \{\n[\s\S]*?^\}',s)
assert m
Path(sys.argv[2]).write_text('package ru.dikora.app.data.knowledge\n'+m.group())
PY
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/core/"{FavoriteIdStore,OfflineOverviewPolicy,LocalTextQuery}.kt "$src/backup/RestoreAdmission.kt" "$src/backup/RestoreWriteBarrier.kt" "$src/knowledge/"{KnowledgeCollectionModels,KnowledgeCollectionRepository}.kt "$scratch/CollectionContract.kt" "$root/scripts/local/Cycle034Checks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" cycle034.Cycle034ChecksKt
