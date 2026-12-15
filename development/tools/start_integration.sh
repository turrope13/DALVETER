#!/bin/sh
set -eu
umask 077
[ "${PREFIX:-}" = /data/data/com.termux/files/usr ] || { echo RUN_IN_TERMUX; exit 2; }
B="/sdcard/Download/DALVETER_DEV_LAB/DALVETER_INTEGRATION"
[ ! -s "$B/integration.done" ] && [ ! -s "$B/DALVETER_MASTER_VALIDATED.tar.gz" ] && [ ! -e "$HOME/dalveter-integration/lock" ] || { echo EXISTING_RESULT_OR_ACTIVE_RUN_PRESERVED; exit 3; }
printf '%s  %s\n' 61157ab84d1744e246ff50ca626cb77e59da3c96e22dcf701391471e90eaa2a7 "$B/integrate_checked.py" d9bbe71c13d6149e9c4cf82c7b8d905ae1c3f706e297711e1bb47ea36259cb63 "$B/CandidateRegression.kt" | sha256sum -c -
I=$(mktemp -d "$HOME/.dalveter-integrator.XXXXXXXX")
cp "$B/integrate_checked.py" "$I/run.py"
printf '%s  %s\n' 61157ab84d1744e246ff50ca626cb77e59da3c96e22dcf701391471e90eaa2a7 "$I/run.py" | sha256sum -c -
python -m py_compile "$I/run.py"
(
 rc=0
 python -u "$I/run.py" || rc=$?
 printf 'EXIT_CODE=%s\n' "$rc"
 printf '%s\n' "$rc" > "$B/integration.done"
) 2>&1 | tee "$B/integration.log"
[ -s "$B/integration.done" ] || exit 11
exit "$(cat "$B/integration.done")"
