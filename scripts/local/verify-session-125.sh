#!/usr/bin/env bash
# Host-only reproduction of successful snapshot 125 checks; not Android acceptance.
set -euo pipefail
cd "$(dirname "$0")/../.."
export PYTHONDONTWRITEBYTECODE=1
(cd scripts/qa && python3 -m unittest discover -s tests)
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 -m unittest discover -s scripts/local -p 'test_*.py'
for group in cycle-095-096 cycle-097-098 backup-safety cycle-085; do
  bash "scripts/local/check-$group.sh"
done
