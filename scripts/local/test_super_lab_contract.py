#!/usr/bin/env python3
"""Super Lab must keep compile logs and never package APK/AAB."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WF = ROOT / ".github/workflows/dalveter-super-lab-android.yml"


def main() -> None:
    text = WF.read_text(encoding="utf-8")
    if "assemble" in text.split("Run partitioned Android JVM")[-1] and ":app:assemble" in text:
        raise SystemExit("FAIL Super Lab must not assemble APK")
    if "super-lab-gradle.txt" not in text:
        raise SystemExit("FAIL Super Lab must persist the Gradle console log")
    runner = (ROOT / "scripts/ci/super-lab-run-gradle.sh").read_text(encoding="utf-8")
    if "2>&1" not in runner or "PIPESTATUS[0]" not in runner:
        raise SystemExit("FAIL Super Lab Gradle runner must keep stdout, stderr and the exit code")
    if "super-lab-run-gradle.sh" not in text:
        raise SystemExit("FAIL Super Lab workflow must use the Gradle runner")
    if ":app:compileDebugKotlin :" in text.replace("\n", " "):
        raise SystemExit("FAIL compile job must not duplicate compileDebugKotlin")
    if "compile-kotlin:" not in text or ":app:compileDebugUnitTestKotlin" not in text:
        raise SystemExit("FAIL Super Lab must compile Kotlin before JVM shards")
    if "super-lab-gradle-summary.py" not in runner or "GITHUB_STEP_SUMMARY" not in (
        ROOT / "scripts/ci/super-lab-gradle-summary.py"
    ).read_text(encoding="utf-8"):
        raise SystemExit("FAIL Super Lab must write a Gradle Job Summary")
    if "if-no-files-found: warn" not in text:
        raise SystemExit("FAIL Super Lab artifacts must tolerate a compile-time miss")
    if "dalveterNativeAi=false" not in text:
        raise SystemExit("FAIL Super Lab must keep native AI off")
    header = (ROOT / "app/src/main/java/ru/dikora/app/data/map/MapsforgeHeaderCoverage.kt").read_text(encoding="utf-8")
    if "readable: (Tile) -> Boolean" not in header:
        raise SystemExit("FAIL mapsforgeTilePresent must take Mapsforge Tile")
    print("PASS Super Lab compile-log and Mapsforge tile contract")


if __name__ == "__main__":
    main()
