#!/usr/bin/env bash
# Source explicitly. Point only at the verified persistent installation.
if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
  echo 'Use: source .devcontainer/source-lab-env.sh' >&2
  exit 2
fi
export DALVETER_LAB_HOME="${DALVETER_LAB_HOME:-/workspaces/.dalveter-cloud}"
if [[ -x /usr/lib/jvm/msopenjdk-current/bin/java ]] &&
   /usr/lib/jvm/msopenjdk-current/bin/java -version 2>&1 | grep -q 'version "17\.'; then
  export JAVA_HOME=/usr/lib/jvm/msopenjdk-current
  export PATH="$JAVA_HOME/bin:$PATH"
fi
if [[ -d "$DALVETER_LAB_HOME/sdk/platforms/android-35" ]]; then
  export ANDROID_HOME="$DALVETER_LAB_HOME/sdk"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
  export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/cmake/3.22.1/bin:$PATH"
fi
if [[ -x "$DALVETER_LAB_HOME/node/bin/node" ]]; then
  export PATH="$DALVETER_LAB_HOME/node/bin:$PATH"
fi
dv_detekt() { java -jar "$DALVETER_LAB_HOME/verified-tools/detekt-cli-1.23.8-all.jar" "$@"; }
dv_ktlint() { java -jar "$DALVETER_LAB_HOME/verified-tools/ktlint-cli-1.5.0-all.jar" "$@"; }
dv_gitleaks() { "$DALVETER_LAB_HOME/verified-tools/gitleaks-v8.30.0" "$@"; }
dv_osv() { "$DALVETER_LAB_HOME/verified-tools/osv-scanner-v2.7.0" "$@"; }
