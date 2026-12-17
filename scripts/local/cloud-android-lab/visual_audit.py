#!/usr/bin/env python3
"""Audit local Robolectric screenshots from DalveterLayoutMatrixTest; no device or uploads."""
import argparse
import csv
import json
from pathlib import Path

from PIL import Image, ImageChops

WIDTHS = {320: 640, 360: 760, 390: 844, 480: 900, 600: 1000, 840: 1000}
SCALES = (100, 125, 150, 200)
SCENARIOS = ("field-light", "field-dark", "home-light", "home-dark")


def different(a: Image.Image, b: Image.Image) -> bool:
    if a.size != b.size:
        return True
    extrema = ImageChops.difference(a.convert("RGBA"), b.convert("RGBA")).getextrema()
    return any(high != 0 for _, high in extrema)


def audit(path: Path, baseline: Path | None = None) -> dict:
    expected = {f"{name}-{w}-{s}.png": (w, h)
                for name in SCENARIOS for w, h in WIDTHS.items() for s in SCALES}
    present = {f.name for f in path.glob("*.png")}
    errors = [f"missing {n}" for n in sorted(set(expected)-present)]
    errors.extend(f"unexpected {n}" for n in sorted(present-set(expected)))
    changed = []
    for filename in sorted(expected.keys() & present):
        try:
            with Image.open(path / filename) as image:
                if image.format != "PNG" or image.size != expected[filename]:
                    errors.append(f"wrong format or dimensions: {filename}")
                rgba = image.convert("RGBA")
                if rgba.getchannel("A").getextrema() != (255, 255):
                    errors.append(f"non-opaque full-window frame: {filename}")
                rgb = rgba.convert("RGB")
                if all(lo == hi for lo, hi in rgb.getextrema()):
                    errors.append(f"uniform frame: {filename}")
                if baseline:
                    other_path = baseline / filename
                    if not other_path.is_file():
                        errors.append(f"baseline missing {filename}")
                    else:
                        with Image.open(other_path) as other:
                            if different(rgba, other):
                                changed.append(filename)
        except (OSError, ValueError) as exc:
            errors.append(f"cannot decode {filename}: {type(exc).__name__}")
    for scenario in SCENARIOS:
        try:
            with (path / f"{scenario}.tsv").open(encoding="utf-8", newline="") as file:
                rows = list(csv.DictReader(file, delimiter="\t"))
            sw = {(int(r["width"]), int(r["height"]), int(r["scale"])) for r in rows}
            if len(rows) != 24 or sw != {(w, h, s) for w, h in WIDTHS.items() for s in SCALES}:
                errors.append(f"incomplete TSV matrix: {scenario}")
            for r in rows:
                if int(r["overflow"]) > 0:
                    errors.append(f"text overflow: {scenario} {r['width']}dp {r['scale']}% ({r['overflow']})")
                if int(r["texts"]) < 4:
                    errors.append(f"too few text layouts: {scenario} {r['width']}dp {r['scale']}%")
        except (OSError, ValueError, KeyError) as exc:
            errors.append(f"invalid TSV for {scenario}: {type(exc).__name__}")
    return {
        "expected_frames": len(expected),
        "present_frames": len(present),
        "baseline_comparison": baseline is not None,
        "changed_frames": changed,
        "failures": errors,
    }


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("screens", type=Path)
    p.add_argument("--baseline", type=Path)
    a = p.parse_args()
    result = audit(a.screens, a.baseline)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if result["failures"] or result["changed_frames"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
