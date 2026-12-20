#!/usr/bin/env python3
"""Check recognisable geographic samples in the exact bundled Android vector."""
from pathlib import Path
import re
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
ASSET = ROOT / "app/src/main/res/drawable/dv_starter_basemap.xml"
A = "{http://schemas.android.com/apk/res/android}"
LAND = "#70976C"
WATER = "#C6DFE4"


def in_ring(ring, px, py):
    inside = False
    for (x0, y0), (x1, y1) in zip(ring, ring[1:] + ring[:1]):
        if (y0 > py) != (y1 > py) and px < (x1 - x0) * (py - y0) / (y1 - y0) + x0:
            inside = not inside
    return inside


def main():
    vector = ET.parse(ASSET).getroot()
    assert vector.get(A + "viewportWidth") == "800"
    assert vector.get(A + "viewportHeight") == "400"
    paths = []
    for path in vector:
        if path.get(A + "fillType") != "evenOdd":
            continue
        rings = [
            [tuple(map(float, coordinate.split(","))) for coordinate in contour.split("L")]
            for contour in re.findall(r"M([^Z]+)Z", path.get(A + "pathData"))
        ]
        assert rings
        assert all(0 <= x <= 800 and 0 <= y <= 400 for ring in rings for x, y in ring)
        paths.append((path.get(A + "fillColor"), rings))
    assert len(paths) >= 20
    # Interior samples, not suited to coastal or navigational decisions.
    samples = (
        ("western Eurasia (Moscow)", 37.6, 55.8, LAND),
        ("Siberian interior", 88.6, 62.4, LAND),
        ("Russian Far East west of antimeridian", 177.2, 67.5, LAND),
        ("Russian Far East east of antimeridian", -170.4, 66.0, LAND),
        ("Barents Sea", 34.2, 74.4, WATER),
        ("open North Pacific", -164.1, 50.2, WATER),
        ("Caspian Sea", 51.3, 42.8, WATER),
    )
    for name, lon, lat, expected in samples:
        lon = lon + 360 if lon < 0 else lon
        x, y = 800 * (lon - 15) / 186, 400 * (86 - lat) / 47
        actual = WATER
        for color, rings in paths:
            if sum(in_ring(ring, x, y) for ring in rings) % 2:
                actual = color
        assert actual == expected, f"{name}: expected {expected}, got {actual}"
        print(f"PASS {name}")
    print(f"STARTER_BASEMAP_PASS={len(samples)}")


if __name__ == "__main__":
    main()
