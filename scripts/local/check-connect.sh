#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
kotlinc -jvm-target 17 "$root/app/src/main/java/ru/dikora/app/data/backup/RestoreAdmission.kt" "$root"/app/src/main/java/ru/dikora/app/data/connect/*.kt "$root/scripts/local/ConnectChecks.kt" -include-runtime -d "$scratch/connect.jar"
java -jar "$scratch/connect.jar"
