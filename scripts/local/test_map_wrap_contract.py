#!/usr/bin/env python3
"""Wrapping Pacific map headers must stay short-arc and not invert Europe."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COV = ROOT / "app/src/main/java/ru/dikora/app/data/map/OfflineMapCoverage.kt"
CAM = ROOT / "app/src/main/java/ru/dikora/app/data/map/OfflineMapInitialViewport.kt"
PROBE = ROOT / "app/src/main/java/ru/dikora/app/data/map/MapVerificationProbe.kt"
CATALOG = ROOT / "app/src/main/java/ru/dikora/app/data/map/OfflineMapCatalog.kt"
RENDERER = ROOT / "app/src/main/java/ru/dikora/app/ui/map/MapsforgeMapProvider.kt"


def main() -> None:
    cov = COV.read_text(encoding="utf-8")
    cam = CAM.read_text(encoding="utf-8")
    probe = PROBE.read_text(encoding="utf-8")
    catalog = CATALOG.read_text(encoding="utf-8")
    renderer = RENDERER.read_text(encoding="utf-8")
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
    if "bounds.centralLongitude()" not in probe:
        raise SystemExit("FAIL verification probe still averages wrapping longitudes into the gap")
    if "box.minLongitude <= box.maxLongitude" in catalog:
        raise SystemExit("FAIL catalog import still rejects wrapping Pacific headers")
    if "maxLon !in minLon..180.0" in catalog:
        raise SystemExit("FAIL catalog index still rejects persisted wrapping coverage")
    if "coverage.valid" not in catalog or "!parsed.valid" not in catalog:
        raise SystemExit("FAIL catalog does not validate wrapping coverage through OfflineMapCoverage")
    if "if (!bounds.wrapsDateline)" not in renderer or "setMapLimit" not in renderer:
        raise SystemExit("FAIL Mapsforge still applies a linear mapLimit to wrapping headers")
    if "coverageFromHeaderAndTiles" not in cov:
        raise SystemExit("FAIL wrap inference still uses two header longitudes without tile evidence")
    if "tilePresent" not in cov:
        raise SystemExit("FAIL coverageFromHeaderAndTiles missing tile occupancy callback")
    header = (ROOT / "app/src/main/java/ru/dikora/app/data/map/MapsforgeHeaderCoverage.kt").read_text(encoding="utf-8")
    if "readMapsforgeHeaderCoverage" not in header or "offlineCoverageFromHeaderAndTiles" not in header:
        raise SystemExit("FAIL Mapsforge header/tile coverage reader missing")
    if "readable: (Tile) -> Boolean" not in header or "longitudeToTileX" not in header:
        raise SystemExit("FAIL mapsforgeTilePresent must construct Mapsforge Tile without retyping indices")
    if "offlineCoverageFromHeaderAndTiles" not in catalog or "offlineCoverageFromHeaderAndTiles" not in renderer:
        raise SystemExit("FAIL catalog/renderer still convert Mapsforge bounds without tile reads")
    # Opening the store and reading its diagnostic tiles must stay on the
    # same background I/O path. The Compose state update follows that block.
    effect = renderer.split("LaunchedEffect(mapView, entry.id, file.absolutePath)", 1)[1]
    opening = effect.split("withContext(Dispatchers.IO) {", 1)[1]
    depth = 1
    for end, char in enumerate(opening):
        depth += (char == "{") - (char == "}")
        if depth == 0:
            break
    else:
        raise SystemExit("FAIL Mapsforge diagnostic I/O block does not close")
    io_body, after_io = opening[:end], opening[end + 1:]
    if "MapFile(file)" not in io_body or "offlineCoverageFromHeaderAndTiles()" not in io_body:
        raise SystemExit("FAIL Mapsforge diagnostic tile reads must execute inside Dispatchers.IO")
    if "coverage = bounds" in io_body or "coverage = bounds" not in after_io:
        raise SystemExit("FAIL Mapsforge coverage state must be updated after Dispatchers.IO")
    print("PASS wrapping Pacific map header contract")


if __name__ == "__main__":
    main()
