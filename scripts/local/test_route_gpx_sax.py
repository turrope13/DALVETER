#!/usr/bin/env python3
"""Route GPX import must use the same SAX DTD/entity lock as KML."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GPX = ROOT / "app/src/main/java/ru/dikora/app/data/map/RouteGpxImport.kt"
KML = ROOT / "app/src/main/java/ru/dikora/app/data/map/RouteKmlImport.kt"


def main() -> None:
    gpx = GPX.read_text(encoding="utf-8")
    kml = KML.read_text(encoding="utf-8")
    for needle in (
        "DefaultHandler2",
        "startDTD",
        "external-general-entities",
        "external-parameter-entities",
        "lexical-handler",
    ):
        if needle not in gpx:
            raise SystemExit(f"FAIL RouteGpxImport missing {needle}")
        if needle not in kml:
            raise SystemExit(f"FAIL RouteKmlImport missing {needle}")
    print("PASS route GPX SAX hardening matches KML")


if __name__ == "__main__":
    main()
