#!/usr/bin/env bash
# Targeted host regression for snapshot 110; requires prior source ZIP for migration test.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
[[ $# == 1 && -f "$1" ]] || { echo "Pass the absolute path to source ZIP 105" >&2; exit 2; }
base=$(realpath "$1")
cd "$root"
export PYTHONDONTWRITEBYTECODE=1
for group in knowledge-discovery ai-evidence cycle-041 cycle-042; do bash "scripts/local/check-$group.sh"; done
bash scripts/local/check-cycle-064.sh "$base"
(cd scripts/qa && python3 -m unittest discover -s tests)
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 -m unittest discover -s scripts/local -p 'test_*.py'
python3 scripts/knowledge/audit_catalog.py
