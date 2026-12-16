#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/env.sh"
cd "${1:?Pass a DALVETER checkout}"
export DALVETER_CI_MAVEN_MIRROR=1
args=(--no-daemon --console=plain -PdalveterNativeAi=false)
mapfile -t proxy < <(python3 - <<'PY'
import os
from urllib.parse import urlsplit
u=urlsplit(os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy',''))
if u.hostname and u.port and not u.username and not u.password:
 print(u.hostname)
 print(u.port)
PY
)
if [[ "${#proxy[@]}" -eq 2 ]]; then
  args+=("-Dhttps.proxyHost=${proxy[0]}" "-Dhttps.proxyPort=${proxy[1]}" "-Dhttp.proxyHost=${proxy[0]}" "-Dhttp.proxyPort=${proxy[1]}")
fi
if test -r /etc/ssl/certs/java/cacerts; then args+=(-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts); fi
gradle "${args[@]}" :app:compileDebugKotlin --dry-run 2>&1 | tee "$toolchain/dalveter-task-graph.txt"
grep -q '^:app:compileDebugKotlin SKIPPED$' "$toolchain/dalveter-task-graph.txt"
if grep -Eiq '^:[^ ]*:(assemble[^ ]*|bundle(Debug|Release)(AndroidTest)?|install[^ ]*|sign(Debug|Release)Bundle|package[^ ]*(Apk|Bundle)[^ ]*|package(Debug|Release)(AndroidTest)?)[[:space:]]' "$toolchain/dalveter-task-graph.txt"; then
  echo "Unexpected packaging task" >&2
  exit 1
fi
gradle "${args[@]}" :app:compileDebugKotlin 2>&1 | tee "$toolchain/dalveter-compile.txt"
test ! -d app/build/outputs/apk
test ! -d app/build/outputs/bundle
