#!/usr/bin/env bash
# Targeted host regression for snapshot 115. Does not certify Android runtime.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
export PYTHONDONTWRITEBYTECODE=1
for group in cycle-042 cycle-046 cycle-032; do bash "scripts/local/check-$group.sh"; done
(cd scripts/qa && python3 -m unittest discover -s tests)
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 -m unittest discover -s scripts/local -p 'test_*.py'
