#!/usr/bin/env python3
"""Verify pinned Home icons and draft VectorDrawable geometry. Optional Inkscape/Pillow pixel parity; not Android."""
import argparse
from decimal import Decimal
import hashlib
import json
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
SVG = "{http://www.w3.org/2000/svg}"
ANDROID = "{http://schemas.android.com/apk/res/android}"
FILES = {
    "home-map.svg": "dv_home_quick_map_24.xml",
    "home-weather.svg": "dv_home_quick_weather_24.xml",
    "home-expedition.svg": "dv_home_quick_expedition_24.xml",
}
DIMENSIONS = {"width": "24dp", "height": "24dp", "viewportWidth": "24", "viewportHeight": "24"}
STROKE = {"strokeColor": "#FF000000", "strokeWidth": "1.8", "strokeLineCap": "round", "strokeLineJoin": "round"}
RASTER_SIZES = (24, 48)
THEMES = ("light", "dark")


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def pinned(path, expected):
    data = path.read_bytes()
    require(len(data) <= 24576 and hashlib.sha256(data).hexdigest() == expected, f"{path.name}: pin mismatch")
    return data


def xml(data):
    require(not re.search(rb"<!\s*(DOCTYPE|ENTITY)", data, re.I), "forbidden XML declaration")
    return ET.fromstring(data)


def number(n):
    return format(n.normalize(), "f")


def circle_path(node):
    x, y, radius = (Decimal(node.attrib[key]) for key in ("cx", "cy", "r"))
    require(radius > 0, "circle radius must be positive")
    top = f"{number(x)} {number(y-radius)}"
    points = (f"{number(x+radius)} {number(y)}", f"{number(x)} {number(y+radius)}",
              f"{number(x-radius)} {number(y)}", top)
    # Quarter arcs avoid a degenerate half-circle at a diameter boundary.
    arc = f"A{number(radius)} {number(radius)} 0 0 1 "
    return "M" + top + "".join(arc + point for point in points) + "Z"


def svg_paths(root):
    require(root.tag == SVG + "svg" and [root.get(k) for k in ("width", "height", "viewBox")]
            == ["24", "24", "0 0 24 24"], "unexpected SVG viewport")
    paths = []
    for group in root:
        if group.tag in (SVG + "title", SVG + "desc"):
            require(len(group) == 0, "invalid SVG metadata")
            continue
        require(group.tag == SVG + "g" and group.attrib == {
            "fill": "none", "stroke": "currentColor", "stroke-width": "1.8",
            "stroke-linecap": "round", "stroke-linejoin": "round",
        }, "unsupported SVG paint or transform")
        for item in group:
            require(len(item) == 0, "nested SVG data")
            keys = {"d"} if item.tag == SVG + "path" else {"cx", "cy", "r"}
            require(item.tag in (SVG + "path", SVG + "circle")
                    and set(item.attrib) in (keys, keys | {"fill"}), "unsupported SVG primitive")
            fill = item.get("fill", "none")
            require(fill in ("none", "currentColor"), "unexpected SVG fill")
            path = item.get("d") if item.tag == SVG + "path" else circle_path(item)
            paths.append({"pathData": path, "fillColor": "#FF000000" if fill == "currentColor" else "#00000000",
                          **STROKE})
    return paths


def android_paths(root):
    require(root.tag == "vector" and root.attrib == {ANDROID + k: v for k, v in DIMENSIONS.items()},
            "unexpected VectorDrawable viewport, root tint or other root attributes")
    paths = []
    for leaf in root:
        require(leaf.tag == "path" and len(leaf) == 0 and not (leaf.text or "").strip(),
                "unexpected VectorDrawable content")
        keys = set(STROKE) | {"pathData", "fillColor"}
        require(set(leaf.attrib) == {ANDROID + k for k in keys}, "unexpected path property")
        path = {k: leaf.attrib[ANDROID + k] for k in keys}
        require(all(path[k] == value for k, value in STROKE.items()) and
                path["fillColor"] in ("#00000000", "#FF000000"), "unexpected VectorDrawable paint")
        paths.append(path)
    return paths


def projection(paths):
    root = ET.Element(SVG + "svg", width="24", height="24", viewBox="0 0 24 24")
    for path in paths:
        ET.SubElement(root, SVG + "path", {
            "d": path["pathData"], "fill": "currentColor" if path["fillColor"] == "#FF000000" else "none",
            "stroke": "currentColor", "stroke-width": path["strokeWidth"],
            "stroke-linecap": path["strokeLineCap"], "stroke-linejoin": path["strokeLineJoin"],
        })
    return root


def raster(root, color, size, target):
    from PIL import Image

    require(re.fullmatch(r"#[a-fA-F0-9]{6}", color), "invalid preview color")
    root.set("style", f"color:{color}")
    svg = target.with_suffix(".svg")
    svg.write_bytes(ET.tostring(root, encoding="utf-8", default_namespace=None))
    subprocess.run(["inkscape", str(svg), "--export-type=png", f"--export-filename={target}",
                    f"--export-width={size}", f"--export-height={size}", "--export-background-opacity=0"],
                   check=True, capture_output=True, timeout=30)
    with Image.open(target) as source:
        result = source.convert("RGBA")
    require(result.size == (size, size), "unexpected PNG dimensions")
    return result


def compare(original, projected, bg, size, gate):
    from PIL import Image, ImageChops

    a, b = [im.getchannel("A") for im in (original, projected)]
    bounds = a.getbbox()
    require(bounds and bounds == b.getbbox(), "alpha bounds differ")
    margins = (bounds[0], bounds[1], size-bounds[2], size-bounds[3])
    require(min(margins) >= gate["minimumTransparentEdgePx"], "render clipping")
    hist = ImageChops.difference(a, b).histogram()
    count = size*size - hist[0]
    max_alpha = max(i for i, n in enumerate(hist) if n)
    frames = [Image.alpha_composite(Image.new("RGBA", (size, size), bg), im).convert("RGB")
              for im in (original, projected)]
    rgb_delta = max(hi for _, hi in ImageChops.difference(*frames).getextrema())
    require(max_alpha <= gate["maxAlphaDeltaPerPixel"] and rgb_delta <= gate["maxCompositeRgbDeltaPerChannel"]
            and count / (size*size) <= gate["maxDifferingAlphaPixelFraction"], "pixel parity tolerance exceeded")
    return {"sizePx": size, "alphaBounds": list(bounds), "alphaChangedPixels": count,
            "maxAlphaDelta": max_alpha, "maxCompositeRgbDelta": rgb_delta}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--structure-only", action="store_true", help="No Inkscape/Pillow raster check")
    args = parser.parse_args()
    manifest = json.loads((ROOT / "manifest.json").read_bytes())
    original_manifest = json.loads(pinned(ROOT.parent / "manifest.json", manifest["sourceManifestSha256"]))
    require({k: v["xml"] for k, v in manifest["assets"].items()} == FILES, "unexpected artifact scope")
    gate = manifest["rasterAcceptance"]
    require(gate["sizesPx"] == list(RASTER_SIZES) and gate["variants"] == list(THEMES), "unexpected raster scope")
    require(gate["maxAlphaDeltaPerPixel"] == gate["maxCompositeRgbDeltaPerChannel"]
            == gate["maxDifferingAlphaPixelFraction"] == 0 and gate["sameAlphaBounds"] is True
            and gate["minimumTransparentEdgePx"] == 1, "unexpected parity threshold")
    result = {}
    with TemporaryDirectory(prefix="dalveter-vector-parity-") as tmp:
        folder = Path(tmp)
        for logo, file in FILES.items():
            pins = manifest["assets"][logo]
            src = xml(pinned(ROOT.parent / logo, pins["svgSha256"]))
            vector = xml(pinned(ROOT / file, pins["xmlSha256"]))
            paths = android_paths(vector)
            require(paths == svg_paths(src) and len(paths) == pins["orderedPaths"], f"{file}: ordered geometry mismatch")
            result[file] = []
            if not args.structure_only:
                for theme in THEMES:
                    paint = original_manifest["assets"][logo]["appearance"][theme]
                    for size in RASTER_SIZES:
                        original = raster(src, paint["foreground"], size, folder / "source.png")
                        projected = raster(projection(paths), paint["foreground"], size, folder / "projection.png")
                        result[file].append({"theme": theme, **compare(original, projected, paint["background"], size, gate)})
    print(json.dumps({"structurePassed": len(FILES), "rasterPairs": sum(map(len, result.values())),
                      "androidRuntime": "NOT_RUN", "results": result}, sort_keys=True))


if __name__ == "__main__":
    main()
