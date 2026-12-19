#!/usr/bin/env bash
# Run Gradle with stdout+stderr teed, keep the real exit code, write Job Summary.
set -euo pipefail
log=${1:?log path}
title=${2:?summary title}
shift 2
set +e
"$@" 2>&1 | tee "$log"
rc=${PIPESTATUS[0]}
set -e
python3 scripts/ci/super-lab-gradle-summary.py --log "$log" --title "$title" --exit "$rc"
exit "$rc"
