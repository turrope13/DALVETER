#!/usr/bin/env bash
# Reproducible Super Lab host session. No APK/AAB, no paid APIs, no branch switch.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"
export PYTHONDONTWRITEBYTECODE=1

branch=$(git rev-parse --abbrev-ref HEAD)
expected=${DALVETER_SESSION_BRANCH:-arena/f693796a-dalveter}
if [[ "$branch" != "$expected" ]]; then
    echo "WORKING_BRANCH=$branch expected $expected" >&2
    exit 3
fi
echo "SESSION_BRANCH=$branch"
echo "HEAD=$(git rev-parse HEAD)"

python3 scripts/local/check-integrated-vectors.py
python3 scripts/local/test_journal_sqlite_audit.py
python3 scripts/local/test_journal_write_guards.py
python3 scripts/local/test_restore_checkpoint.py
python3 scripts/local/test_llama_backend_contract.py
python3 scripts/local/test_superlab_ci_dedupe.py
python3 scripts/local/test_route_gpx_sax.py
python3 scripts/local/test_map_wrap_contract.py
python3 research/test_workflow_policy.py -q
bash -n scripts/local/arena-headless-env.sh
bash -n scripts/local/check-restore-scoped-metadata.sh
bash -n scripts/local/super-lab-session.sh

if command -v g++ >/dev/null; then
    exe=$(mktemp)
    g++ -std=c++17 -Wall -Wextra -Werror -UNDEBUG -Iapp/src/main/cpp \
        app/src/test/cpp/inference_policy_test.cpp -o "$exe"
    "$exe"
    rm -f "$exe"
else
    echo "NATIVE_POLICY_COMPILE=NOT_RUN (no g++)"
fi

if command -v kotlinc >/dev/null && command -v java >/dev/null; then
    bash scripts/local/check-restore-scoped-metadata.sh
    bash scripts/local/check-connect.sh
else
    echo "KOTLIN_HOST_CHECKS=NOT_RUN (no java/kotlinc)"
fi

echo "SUPER_LAB_SESSION_HOST=PASS"
