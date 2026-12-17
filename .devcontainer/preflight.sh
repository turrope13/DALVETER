#!/usr/bin/env bash
set -euo pipefail
test "$(uname -m)" = x86_64
printf 'CPU: '; nproc
free -h
df -h .
java -version
for bin in git clang cmake python3 sqlite3 shellcheck tigervncserver websockify startxfce4 opencode; do
  command -v "$bin"
done
opencode --version
printf '%s\n' 'KVM (informational only):'
if [[ -c /dev/kvm && -r /dev/kvm && -w /dev/kvm ]]; then echo present; else echo unavailable; fi
printf '%s\n' 'Preflight finished. No APK/AAB build, SDK license acceptance or model calls performed.'
