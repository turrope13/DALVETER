#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
javac --release 17 -d "$scratch" "$root/app/src/main/java/com/google/openlocationcode/OpenLocationCode.java" "$root/app/src/main/java/ru/dikora/app/data/map/FieldPlusCode.java" "$root/scripts/local/FieldPlusCodeChecks.java"
data="$root/scripts/local/fixtures/open-location-code"
if [[ "${1:-}" == "--upstream" ]]; then
    java -cp "$scratch" FieldPlusCodeChecks "$data/encoding.csv" "$data/decoding.csv"
else
    for name in encoding decoding; do
        awk '!/^#/ && NF && n<25 {print; n++} END {if(n!=25) exit 1}' "$data/$name.csv" > "$scratch/$name.csv"
    done
    java -cp "$scratch" FieldPlusCodeChecks "$scratch/encoding.csv" "$scratch/decoding.csv"
fi
