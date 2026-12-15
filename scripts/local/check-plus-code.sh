#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
javac --release 17 -d "$scratch" "$root/app/src/main/java/com/google/openlocationcode/OpenLocationCode.java" "$root/app/src/main/java/ru/dikora/app/data/map/FieldPlusCode.java" "$root/scripts/local/FieldPlusCodeChecks.java"
data="$root/scripts/local/fixtures/open-location-code"
# Keep the original strict adapter/sample test, then separately reproduce upstream's full contract.
for name in encoding decoding; do
    awk '!/^#/ && NF && n<25 {print; n++} END {if(n!=25) exit 1}' "$data/$name.csv" > "$scratch/$name.csv"
done
java -cp "$scratch" FieldPlusCodeChecks "$scratch/encoding.csv" "$scratch/decoding.csv"
if [[ "${1:-}" == "--upstream" ]]; then
    javac --release 17 -cp "$scratch" -d "$scratch" "$root/scripts/local/OpenLocationCodeUpstreamChecks.java"
    java -cp "$scratch" com.google.openlocationcode.OpenLocationCodeUpstreamChecks "$data/encoding.csv" "$data/decoding.csv"
fi
