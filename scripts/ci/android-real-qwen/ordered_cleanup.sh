#!/usr/bin/env bash
# Shell helper for the temporary Android real-model diagnostic only.
# Caller owns an isolated process group created via setsid and confirms its PID.

dalveter_group_state() {
    local group=$1 snapshot
    snapshot=$(ps -eo pgid=,stat=) || return 2
    # Zombies cannot modify the AVD; a surviving live descendant can.
    awk -v group="$group" '$1 == group && $2 !~ /^Z/ { live=1 } END {exit !live}' <<< "$snapshot"
}

dalveter_wait_group() {
    local group=$1 polls=$2 attempt rc
    for ((attempt=0; attempt<=polls; attempt++)); do
        if dalveter_group_state "$group"; then
            if ((attempt < polls)); then sleep 0.1; fi
        else
            rc=$?
            if ((rc == 1)); then return 0; fi
            return 2
        fi
    done
    return 1
}

# 0 = graceful; 3 = forced shutdown confirmed; 4 = no proof of shutdown.
dalveter_stop_group() {
    local group=$1 request_stop=$2 soft=$3 term=$4 hard=$5 rc
    if dalveter_group_state "$group"; then
        "$request_stop" || printf '%s\n' "Graceful shutdown request did not complete" >&2
    else
        rc=$?
        if ((rc == 1)); then wait "$group" 2>/dev/null || true; return 0; fi
        return 4
    fi
    if dalveter_wait_group "$group" "$soft"; then wait "$group" 2>/dev/null || true; return 0
    else rc=$?; if ((rc != 1)); then return 4; fi; fi
    printf '%s\n' "Graceful emulator shutdown exceeded its wait budget; escalating" >&2
    kill -TERM -- "-$group" 2>/dev/null || true
    if dalveter_wait_group "$group" "$term"; then wait "$group" 2>/dev/null || true; return 3
    else rc=$?; if ((rc != 1)); then return 4; fi; fi
    kill -KILL -- "-$group" 2>/dev/null || true
    if dalveter_wait_group "$group" "$hard"; then wait "$group" 2>/dev/null || true; return 3; fi
    return 4
}

# Always keep a genuine main-step failure. Never remove a directory while
# the isolated group that owns it may still be writing asynchronously.
dalveter_finish_runner() {
    local primary=$1 group=$2 confirmed=$3 work=$4 request_stop=$5
    local soft=$6 term=$7 hard=$8 cleanup=0
    if [[ -n "$group" ]]; then
        if [[ "$confirmed" == 1 ]]; then
            dalveter_stop_group "$group" "$request_stop" "$soft" "$term" "$hard" || cleanup=$?
        else
            cleanup=4
        fi
    fi
    if ((cleanup == 0 || cleanup == 3)); then
        if ! rm -rf -- "$work"; then
            printf '%s\n' "Temporary cleanup failed after emulator shutdown" >&2
            cleanup=4
        fi
    else
        printf '%s\n' "Emulator shutdown unconfirmed; left temp directory for runner disposal" >&2
    fi
    if ((primary != 0)); then return "$primary"; fi
    return "$cleanup"
}
