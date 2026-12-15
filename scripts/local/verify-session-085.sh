#!/usr/bin/env bash
# Exact offline subset exercised in the 049–085 session. No Android tasks or network.
# Supply the 056 source zip to include the catalog migration test.
set -euo pipefail
cd "$(dirname "$0")/../.."
export PYTHONDONTWRITEBYTECODE=1
if [ "$#" -ne 1 ] || [ ! -f "$1" ]; then
  echo "Pass an absolute path to catalog-revision-33.zip or DALVETER_CYCLE_056_SOURCE.zip" >&2
  exit 2
fi
expected='4b9187a49ec715c6be6e06cb766e724f6f5f55671890ed8fcfaca4bd4c8f504f'
python3 - "$1" "$expected" <<'CHECK'
import sys, hashlib, zipfile
key="DALVETER_UNIFIED/app/src/main/assets/knowledge/catalog-v1.json"
with zipfile.ZipFile(sys.argv[1]) as z:
    if z.getinfo(key).file_size > 32*1024*1024 or hashlib.sha256(z.read(key)).hexdigest()!=sys.argv[2]:
        raise SystemExit("Incorrect 056 input")
CHECK
for group in qa/tests knowledge local; do
    PYTHONPATH="scripts/qa:scripts/$group:scripts" python3 -m unittest discover -s "scripts/$group" -v
done
python3 scripts/knowledge/audit_catalog.py
bash scripts/local/check-ai-evidence.sh
bash scripts/local/check-astronomy.sh
bash scripts/local/check-backup-safety.sh
bash scripts/local/check-cycle-026.sh
bash scripts/local/check-cycle-027.sh
bash scripts/local/check-cycle-028.sh
bash scripts/local/check-cycle-029.sh
bash scripts/local/check-cycle-030.sh
bash scripts/local/check-cycle-031.sh
bash scripts/local/check-cycle-032.sh
bash scripts/local/check-cycle-033.sh
bash scripts/local/check-cycle-035.sh
bash scripts/local/check-cycle-036.sh
bash scripts/local/check-cycle-037.sh
bash scripts/local/check-cycle-038.sh
bash scripts/local/check-cycle-041.sh
bash scripts/local/check-cycle-042.sh
bash scripts/local/check-cycle-043.sh
bash scripts/local/check-cycle-044.sh
bash scripts/local/check-cycle-045.sh
bash scripts/local/check-cycle-046.sh
bash scripts/local/check-cycle-047.sh
bash scripts/local/check-cycle-048.sh
bash scripts/local/check-cycle-056.sh
bash scripts/local/check-cycle-064.sh "$1"
bash scripts/local/check-cycle-068.sh
bash scripts/local/check-cycle-072.sh
bash scripts/local/check-cycle-085.sh
bash scripts/local/check-field-budget.sh
bash scripts/local/check-gear-care.sh
bash scripts/local/check-gear-review.sh
bash scripts/local/check-jvm.sh
bash scripts/local/check-knowledge-discovery.sh
bash scripts/local/check-map-field.sh
bash scripts/local/check-met-forecast.sh
bash scripts/local/check-navigation.sh
bash scripts/local/check-planner-resources.sh
bash scripts/local/check-privacy-search.sh
bash scripts/local/check-route-area.sh
bash scripts/local/check-route-tile-estimate.sh
bash scripts/local/check-trip-history.sh
bash scripts/local/check-trip-map.sh
bash scripts/local/check-unified-places.sh
bash scripts/local/check-weather-cache.sh
bash scripts/local/check-weather-repository-host.sh
