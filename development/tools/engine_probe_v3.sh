#!/bin/sh
set -eu
umask 077
[ "${PREFIX:-}" = /data/data/com.termux/files/usr ] || { echo RUN_IN_TERMUX; exit 2; }
B="/sdcard/Download/DALVETER_DEV_LAB/CONTEXT_LAB_011"
R="$B/engine-$(date +%Y%m%d-%H%M%S)-$$.txt"
echo "Report: $R"
rc=0
proot-distro login --isolated dalveter-agent-lab -- /bin/sh -c '
set -eu
umask 077
OC=/opt/dalveter-opencode/node_modules/.bin/opencode
W=/opt/dalveter-context-lab-011; mkdir -p "$W"; test ! -L "$W"
cd "$W"
mkdir -p home config data cache state
export HOME="$W/home" XDG_CONFIG_HOME="$W/config" XDG_DATA_HOME="$W/data" XDG_CACHE_HOME="$W/cache" XDG_STATE_HOME="$W/state"
unset OPENAI_API_KEY OPENCODE_API_KEY ANTHROPIC_API_KEY OPENROUTER_API_KEY GOOGLE_API_KEY GEMINI_API_KEY
unset OPENCODE_CONFIG OPENCODE_CONFIG_CONTENT
echo "OPENCODE_VERSION=$("$OC" --version)"
echo "SYSTEM_NODE=$(node --version)"
echo "SYSTEM_NPM=$(npm --version)"
if ! node -e "const v=process.versions.node.split(\".\").map(Number);process.exit(v[0]>24||(v[0]===24&&v[1]>=15)?0:1)"; then
  echo "NODE_UPGRADE_NEEDED"
  if ! command -v curl >/dev/null || ! command -v xz >/dev/null; then
    echo INSTALLING_DEBIAN_DOWNLOAD_TOOLS
    export DEBIAN_FRONTEND=noninteractive
    timeout 600 apt-get update
    timeout 600 apt-get install -y --no-install-recommends curl xz-utils ca-certificates
  fi
  command -v curl >/dev/null || { echo CURL_MISSING; exit 4; }
  command -v xz >/dev/null || { echo XZ_MISSING; exit 4; }
  V=v24.15.0
  A=node-$V-linux-arm64.tar.xz
  URL=https://nodejs.org/dist/$V
  echo DOWNLOAD_NODE_START; if [ ! -f "$A" ]; then timeout 900 curl --fail --show-error --silent --connect-timeout 30 --retry 2 --proto =https --tlsv1.2 -C - "$URL/$A" -o "$A.part"; mv "$A.part" "$A"; fi; echo DOWNLOAD_NODE_DONE
  timeout 120 curl --fail --silent --show-error --proto =https --tlsv1.2 "$URL/SHASUMS256.txt" -o SHASUMS256.txt
  grep -E "^[0-9a-f]{64}  $A$" SHASUMS256.txt > one.sha256
  sha256sum -c one.sha256
  echo EXTRACT_NODE; tar -xJf "$A"
  export PATH="$W/node-$V-linux-arm64/bin:$PATH"
fi
echo "ACTIVE_NODE=$(node --version)"
node -e "require(\"node:sqlite\"); console.log(\"NODE_SQLITE_OK\")"
V=$(timeout 45 npm view --registry=https://registry.npmjs.org context-mode version)
case "$V" in 2.*) ;; *) echo "UNEXPECTED_ENGINE_VERSION=$V"; exit 5;; esac
printf "%s\n" "$V" | grep -Eq "^2\.[0-9]+\.[0-9]+$"
echo "CONTEXT_ENGINE_VERSION=$V"
timeout 600 npm install --registry=https://registry.npmjs.org --prefix "$W/engine" --no-audit --no-fund "context-mode@$V"
export PATH="$W/engine/node_modules/.bin:/opt/dalveter-opencode/node_modules/.bin:$PATH"
CM="$W/engine/node_modules/.bin/context-mode"
test -x "$CM"
"$CM" --version
timeout 120 "$OC" plugin add context-mode
timeout 90 "$CM" setup --yes --agents opencode </dev/null
echo "=== Doctor ==="
rc=0
timeout 90 "$CM" doctor --agents opencode </dev/null || rc=$?
echo "DOCTOR_EXIT=$rc"
echo "=== Plugin catalog ==="
timeout 45 "$OC" plugin list || true
echo "ISOLATED_HOME_ONLY=YES"
echo "AI_MODEL=NOT_CALLED"
echo "PRODUCTION_CONFIG_UNCHANGED=YES"
echo "WORKSPACE=$W"
exit "$rc"
' > "$R" 2>&1 || rc=$?
cat "$R"
echo "EXIT_CODE=$rc"
exit "$rc"
