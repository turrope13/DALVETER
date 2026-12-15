#!/usr/bin/env bash
# Targeted host regression for source snapshot 105; not a full Android or release test.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
export PYTHONDONTWRITEBYTECODE=1
for group in map-field cycle-047 gear-review cycle-097-098 navigation cycle-044 cycle-085 ai-evidence cycle-032 cycle-041 cycle-035; do
  bash "scripts/local/check-$group.sh"
done
(cd scripts/qa && python3 -m unittest discover -s tests)
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 -m unittest discover -s scripts/local -p 'test_*.py'
python3 scripts/knowledge/audit_catalog.py
