#!/usr/bin/env python3
"""Generate the bundled overview offline from the pinned Natural Earth input ZIPs."""
from hashlib import sha256
import json
from pathlib import Path
import subprocess
import sys
import tempfile
from zipfile import ZipFile

LAYERS = (
    ("land", "1926c621afd6ac67c3f36639bb1236134a48d82226dc675d3e3df53d02d2a3de", "#70976C"),
    ("lakes", "f2eed3c738a93010770acb0ba44273ea6a83b053641588bc902d9d6fd1cdafcb", "#C6DFE4"),
)
WEST, SOUTH, EAST, NORTH = 15, 39, 201, 86
WIDTH, HEIGHT = 800, 400


def project(lon, lat):
    return WIDTH * (lon - WEST) / (EAST - WEST), HEIGHT * (NORTH - lat) / (NORTH - SOUTH)


def polygons(geometry):
    if geometry is None:
        return
    kind = geometry["type"]
    if kind == "Polygon":
        yield geometry["coordinates"]
    elif kind == "MultiPolygon":
        yield from geometry["coordinates"]
    elif kind == "GeometryCollection":
        for child in geometry["geometries"]:
            yield from polygons(child)
    elif kind not in {"Point", "MultiPoint", "LineString", "MultiLineString"}:
        raise ValueError(f"Unexpected geometry: {kind}")


def path_data(polygon, lon_shift):
    rings = []
    for ring in polygon:
        pts = [project(x + lon_shift, y) for x, y, *_ in ring[:-1]]
        if len(pts) < 3 or any(not (-0.01 <= x <= WIDTH + 0.01 and -0.01 <= y <= HEIGHT + 0.01) for x, y in pts):
            raise ValueError("Invalid projected polygon")
        rings.append("M" + "L".join(f"{x:.1f},{y:.1f}" for x, y in pts) + "Z")
    return "".join(rings)


def main():
    if len(sys.argv) != 4:
        raise SystemExit("usage: generate-starter-basemap.py land.zip lakes.zip output.xml")
    files = [Path(p) for p in sys.argv[1:]]
    paths = [f'    <path android:fillColor="#C6DFE4" android:pathData="M0,0H{WIDTH}V{HEIGHT}H0Z" />']
    graticule = []
    for lon in range(30, 201, 30):
        x, _ = project(lon, NORTH)
        graticule.append(f"M{x:.1f},0V{HEIGHT}")
    for lat in range(45, 86, 15):
        _, y = project(WEST, lat)
        graticule.append(f"M0,{y:.1f}H{WIDTH}")
    with tempfile.TemporaryDirectory() as work:
        root = Path(work)
        for (name, checksum, color), archive in zip(LAYERS, files):
            if sha256(archive.read_bytes()).hexdigest() != checksum:
                raise ValueError(f"Unexpected Natural Earth {name} archive")
            stem = f"ne_110m_{name}"
            with ZipFile(archive) as z:
                for extension in ("shp", "shx", "dbf", "prj"):
                    member = f"{stem}.{extension}"
                    (root / member).write_bytes(z.read(member))
            # The geographic source ends at ±180°. Clip the two halves separately;
            # only the second half moves +360° into this continuous viewport.
            for lo, hi, shift in ((WEST, 180, 0), (-180, EAST - 360, 360)):
                dst = root / f"{stem}-{shift}.geojson"
                subprocess.run([
                    "ogr2ogr", "-f", "GeoJSON", "-makevalid",
                    "-clipsrc", str(lo), str(SOUTH), str(hi), str(NORTH),
                    str(dst), str(root / f"{stem}.shp"),
                ], check=True)
                for feature in json.loads(dst.read_text())["features"]:
                    for polygon in polygons(feature["geometry"]):
                        data = path_data(polygon, shift)
                        if data:
                            paths.append(f'    <path android:fillColor="{color}" android:fillType="evenOdd" android:pathData="{data}" />')
    paths.append(f'    <path android:strokeColor="#55FFFFFF" android:strokeWidth="1.0" android:pathData="{"".join(graticule)}" />')
    files[-1].write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- Natural Earth, public domain; see research/STARTER_BASEMAP_PROVENANCE.md. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{WIDTH // 2}dp" android:height="{HEIGHT // 2}dp"\n'
        f'    android:viewportWidth="{WIDTH}" android:viewportHeight="{HEIGHT}">\n'
        + "\n".join(paths) + "\n</vector>\n", encoding="utf-8",
    )


if __name__ == "__main__":
    main()
