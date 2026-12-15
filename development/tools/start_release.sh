#!/bin/sh
set -eu
umask 077
[ "${PREFIX:-}" = /data/data/com.termux/files/usr ] || { echo RUN_IN_TERMUX; exit 2; }
B="/sdcard/Download/DALVETER_DEV_LAB/DALVETER_LIVE_CENTER"
printf '%s  %s\n' ff96e44273eaff1fb5c45c9dc51f2eaec789c6449881464d28e0201fce1da114 "$B/release_engine.py" c15f49984c6a81b2afb63fde71b45b1adfb6fc3f48cd71706b4ca31ad63f4ab5 "$B/release_context.mjs" 18d28836c225f4763c1ef1e3241c4fe3427274e70499464d3b2c2f2d919dcb29 "$B/GLOBAL_RELEASE_TASK.md" | sha256sum -c -
[ ! -d "$HOME/dalveter-release-engine-v1/lock" ] || { echo ALREADY_RUNNING; exit 3; }
D=$(mktemp -d "$HOME/.dalveter-release-launch.XXXXXXXX")
cp "$B/release_engine.py" "$D/engine.py"
printf '%s  %s\n' ff96e44273eaff1fb5c45c9dc51f2eaec789c6449881464d28e0201fce1da114 "$D/engine.py" | sha256sum -c -
python -m py_compile "$D/engine.py"
python "$D/engine.py" --selftest
exec python -u "$D/engine.py"
