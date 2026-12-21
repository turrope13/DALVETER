#!/usr/bin/env bash
# Local smoke test for the template's pure-Kotlin core.
# Runs WITHOUT Android SDK/Gradle: only kotlinc + java (see bootstrap.sh).
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
command -v kotlinc >/dev/null || { echo "kotlinc not found; run recovery/bootstrap.sh and source env.sh"; exit 1; }
command -v java >/dev/null || { echo "java not found; run recovery/bootstrap.sh and source env.sh"; exit 1; }
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT

cat > "$scratch/LocalChecks.kt" <<'EOF'
import com.example.newapp.core.AppLogic
import com.example.newapp.core.TripDraft

fun main() {
    check(AppLogic.averageSpeedKmh(TripDraft("t", 12.5, 90))!! == 8.333333333333334)
    check(AppLogic.parseDistanceKm(" 12,5 ") == 12.5)
    check(AppLogic.parseDistanceKm("-2") == null)
    val s = AppLogic.summary(TripDraft("t", 12.5, 90))
    check(s == "Trip (12.5 km, 90 min, 8.3 km/h)") { s }
    var threw = false
    try { TripDraft(" ", 1.0, 1) } catch (e: IllegalArgumentException) { threw = true }
    check(threw) { "blank name must be rejected" }
    println("TEMPLATE_LOCAL_CHECKS_PASS: 5/5")
}
EOF

kotlinc -jvm-target 17 \
  "$root/app/src/main/java/com/example/newapp/core/AppLogic.kt" \
  "$scratch/LocalChecks.kt" \
  -include-runtime -d "$scratch/checks.jar"
java -jar "$scratch/checks.jar"
