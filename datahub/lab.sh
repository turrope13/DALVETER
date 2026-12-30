#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
out=$(mktemp -d)
trap 'rm -r -- "$out"' EXIT
python datahub/sources/check.py
python datahub/sources/pilot.py
python -m unittest -v datahub.test_collector datahub.test_packages datahub.test_pilot datahub.test_kurgan datahub.test_d004
python -m datahub.demo "$out/packets" >"$out/result.json"
cat "$out/result.json"
if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
    { echo '### D001 synthetic package replay'; echo '~~~json'; cat "$out/result.json"; echo '~~~'; } >> "$GITHUB_STEP_SUMMARY"
fi
