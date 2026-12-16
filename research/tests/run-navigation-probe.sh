#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
python3 research/audit_upstream.py
javac -d "$tmp" research/upstream/brouter/util/CheapRuler.java research/upstream/brouter/util/CheapAngleMeter.java research/tests/NavigationReferenceProbe.java
java -cp "$tmp" NavigationReferenceProbe
