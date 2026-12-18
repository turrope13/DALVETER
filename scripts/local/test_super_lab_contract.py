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
