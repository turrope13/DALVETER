#!/usr/bin/env bash
# postStart: idempotent, offline, does not start agents, SSH, Gradle or graphical applications.
set -euo pipefail
root="${DALVETER_LAB_HOME:-/workspaces/.dalveter-cloud}"
studio="$root/studio/android-studio"
link="$HOME/.local/opt/android-studio"
if [[ -x "$studio/bin/studio.sh" && -r "$studio/build.txt" ]] && grep -q '^AI-' "$studio/build.txt"; then
  mkdir -p -- "$HOME/.local/opt"
  if [[ ! -e "$link" && ! -L "$link" ]]; then
    ln -s -- "$studio" "$link"
    echo 'PASS restored link to persistent Android Studio'
  elif [[ -L "$link" && "$(readlink -f -- "$link")" == "$(realpath -- "$studio")" ]]; then
    echo 'PASS persistent Android Studio link already present'
  else
    echo 'NOT_RUN existing Android Studio installation left intact'
  fi
else
  echo 'BLOCKED no confirmed Android Studio installation in persistent workspace'
fi
for dir in sdk/platforms/android-35 sdk/ndk/26.3.11579264 sdk/cmake/3.22.1 node/bin context/node_modules/context-mode verified-tools; do
  if [[ -d "$root/$dir" ]]; then printf 'PASS %s\n' "$dir"; else printf 'BLOCKED %s not available in persistent workspace\n' "$dir"; fi
done
echo 'NOT_RUN downloads, model calls and package builds intentionally not executed'
