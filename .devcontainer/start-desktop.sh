#!/usr/bin/env bash
# Interactive: choose a unique VNC password. Do not pass secrets as arguments.
set -euo pipefail
umask 077
mkdir -p "$HOME/.vnc"
if [[ ! -f "$HOME/.vnc/passwd" ]]; then
  tigervncpasswd
fi
chmod 600 "$HOME/.vnc/passwd"
startup="$HOME/.vnc/dalveter-xstartup"
printf '%s\n' '#!/bin/sh' 'unset SESSION_MANAGER' 'unset DBUS_SESSION_BUS_ADDRESS' 'exec dbus-launch --exit-with-session startxfce4' > "$startup"
chmod 700 "$startup"
tigervncserver :1 -localhost yes -SecurityTypes VncAuth -geometry 1280x800 -depth 24 -xstartup "$startup"
trap 'tigervncserver -kill :1 >/dev/null 2>&1 || true' EXIT
# Open private forwarded port 6080, never publish ports 5901 or 6080.
websockify --web=/usr/share/novnc 127.0.0.1:6080 127.0.0.1:5901
