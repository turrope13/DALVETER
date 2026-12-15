#!/usr/bin/env bash
# Reproduce completed host-only checks for snapshot 120. Not a release certificate.
set -euo pipefail
cd "$(dirname "$0")/../.."
export PYTHONDONTWRITEBYTECODE=1
(cd scripts/qa && python3 -m unittest discover -s tests)
python3 -m unittest discover -s scripts/knowledge -p 'test_*.py'
python3 -m unittest discover -s scripts/local -p 'test_*.py'
for group in privacy-search cycle-088 cycle-091 cycle-092 cycle-093 cycle-094; do
  bash "scripts/local/check-$group.sh"
done
