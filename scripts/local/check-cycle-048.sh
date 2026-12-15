#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
src="$root/app/src/main/java/ru/dikora/app/data"
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$src/knowledge/"{KnowledgeModels,KnowledgeBrowseScope,KnowledgeSearchRanking}.kt "$src/weather/"{WeatherModels,WeatherCachePolicy,WeatherMutationGuard,HomeWeatherPreview}.kt "$root/scripts/local/Cycle048Checks.kt" -include-runtime -d "$scratch/checks.jar"
python3 - "$root/app/src/main/assets/knowledge/catalog-v1.json" "$scratch/urls.txt" <<'PYTHON'
import json,sys
from pathlib import Path
rows=json.loads(Path(sys.argv[1]).read_text())['articles']
urls={u for row in rows for u in [row.get('sourceUrl'),*(e.get('sourceUrl') for e in row.get('evidence',[]))] if u is not None}
assert urls and all(isinstance(u,str) and '\n' not in u for u in urls)
Path(sys.argv[2]).write_text('\n'.join(sorted(urls))+'\n')
PYTHON
java -jar "$scratch/checks.jar" "$scratch/urls.txt" "$root/app/src/main/assets/knowledge/photos"
