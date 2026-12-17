#!/usr/bin/env bash
set -euo pipefail
dir=$(cd -- "$(dirname -- "$0")" && pwd)
# shellcheck source=scripts/ci/android-real-qwen/ordered_cleanup.sh
source "$dir/ordered_cleanup.sh"
root=$(mktemp -d)
trap 'rm -rf -- "$root"' EXIT

fail() { printf '%s\n' "$*" >&2; exit 1; }
wait_for_file() {
    for ((probe=0; probe<80; probe++)); do
        [[ -s "$1" ]] && return 0
        sleep 0.05
    done
    fail "Synthetic child did not become ready"
}
marker_group() {
    local work=$1 control=$2
    mkdir -p "$work/avd" "$control"
    setsid bash -c '
        (
            for ((i=0; i<300; i++)); do
                if [[ -e "$2/release" ]]; then
                    mkdir -p "$1/avd"
                    printf "late\n" > "$1/avd/late"
                    printf "wrote while directory existed\n" > "$2/wrote"
                    exit
                fi
                sleep 0.02
            done
        ) &
        printf "%s\n" "$$" > "$2/group"
    ' bash "$work" "$control" &
    group=$!
    wait_for_file "$control/group"
    [[ "$(cat "$control/group")" == "$group" ]] || fail "Unexpected child process group"
    # Group leader exits while its descendant is still waiting to write.
    wait "$group"
    dalveter_group_state "$group" || fail "Expected a live descendant after leader exit"
}

marker_group "$root/red" "$root/red-control"
# Counterfactual of unordered removal: child later recreates temporary files.
rm -rf -- "$root/red"
touch "$root/red-control/release"
wait_for_file "$root/red-control/wrote"
[[ -f "$root/red/avd/late" ]] || fail "Old ordering did not reproduce"
dalveter_wait_group "$group" 30
echo "REPRO unordered cleanup permits a live descendant to recreate the directory"

marker_group "$root/green" "$root/green-control"
request_green() { touch "$root/green-control/release"; }
dalveter_finish_runner 0 "$group" 1 "$root/green" request_green 30 10 10
[[ -s "$root/green-control/wrote" && ! -e "$root/green" ]] || fail "Expected child write then removal"
echo "PASS waits for a graceful descendant after launcher exit, then removes data"

mkdir -p "$root/forced"
setsid bash -c '
    trap "" TERM
    printf "%s\n" "$$" > "$1/group"
    exec sleep 20
' bash "$root/forced" &
group=$!
wait_for_file "$root/forced/group"
[[ "$(cat "$root/forced/group")" == "$group" ]] || fail "Unexpected forced test group"
noop() { :; }
rc=0
dalveter_finish_runner 0 "$group" 1 "$root/forced" noop 0 0 30 || rc=$?
[[ "$rc" == 3 && ! -e "$root/forced" ]] || fail "Forced cleanup must be visible and remove only after termination"
echo "PASS escalation is visible and stops the group before removal"

mkdir -p "$root/unconfirmed"
(
    dalveter_group_state() { return 2; }
    rc=0
    dalveter_finish_runner 0 12345 1 "$root/unconfirmed" noop 1 1 1 || rc=$?
    [[ "$rc" == 4 && -d "$root/unconfirmed" ]] || fail "Cannot remove an unconfirmed directory"
    rc=0
    dalveter_finish_runner 77 12345 1 "$root/unconfirmed" noop 1 1 1 || rc=$?
    [[ "$rc" == 77 && -d "$root/unconfirmed" ]] || fail "Primary error must take precedence"
)
echo "PASS unconfirmed shutdown preserves temp files and keeps primary failure"

mkdir -p "$root/no-group"
rc=0
dalveter_finish_runner 23 '' 0 "$root/no-group" noop 1 1 1 || rc=$?
[[ "$rc" == 23 && ! -e "$root/no-group" ]] || fail "Cannot mask a prelaunch failure during cleanup"
echo "PASS prelaunch error remains visible after ordinary removal"
