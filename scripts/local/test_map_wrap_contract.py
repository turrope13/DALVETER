#!/usr/bin/env python3
"""Wrapping Pacific map headers must stay short-arc and not invert Europe."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COV = ROOT / "app/src/main/java/ru/dikora/app/data/map/OfflineMapCoverage.kt"
CAM = ROOT / "app/src/main/java/ru/dikora/app/data/map/OfflineMapInitialViewport.kt"


def main() -> None:
    cov = COV.read_text(encoding="utf-8")
    cam = CAM.read_text(encoding="utf-8")
    for needle in (
        "wrapsDateline",
        "longitudeSpan",
        "centralLongitude",
        "span <= 180.0",
        "if (bounds.wrapsDateline) return false",
    ):
        if needle not in cov:
            raise SystemExit(f"FAIL OfflineMapCoverage missing {needle}")
    if "bounds.centralLongitude()" not in cam:
        raise SystemExit("FAIL initial camera still averages wrapping longitudes into the gap")
    print("PASS wrapping Pacific map header contract")


if __name__ == "__main__":
    main()
