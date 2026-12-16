#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
# Extract the exact production interfaces, not alternate test implementations.
python3 - "$src/gear" "$scratch" <<'PY'
import re,sys
from pathlib import Path
src,out=map(Path,sys.argv[1:]); parts=[]
for file,cls in [('GearStorage.kt','GearStorage'),('GearPhotoStorage.kt','GearPhotoStorage')]:
    body=(src/file).read_text(); match=re.search(r'(?m)^interface '+cls+r' \{\n[\s\S]*?^\}',body)
    if not match: raise SystemExit('Production interface extraction failed: '+cls)
    parts.append(match.group())
(out/'Contracts.kt').write_text('package ru.dikora.app.data.gear\nimport android.net.Uri\nimport java.io.File\n'+'\n'.join(parts))
(out/'Uri.kt').write_text('package android.net\nclass Uri private constructor()\n')
PY
kotlin_home=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines="$kotlin_home/lib/kotlinx-coroutines-core-jvm.jar"
test -f "$coroutines"
kotlinc -jvm-target 17 -cp "$coroutines" "$src/core/"{LocalTextQuery,StoredNumbers}.kt "$src/gear/"{GearModels,GearCare,GearRepository}.kt "$src/backup/RestoreAdmission.kt" "$src/backup/RestoreWriteBarrier.kt" "$scratch/Contracts.kt" "$scratch/Uri.kt" "$root/scripts/local/Cycle033RepositoryChecks.kt" -include-runtime -d "$scratch/checks.jar"
java -cp "$scratch/checks.jar:$coroutines" cycle033repository.Cycle033RepositoryChecksKt
