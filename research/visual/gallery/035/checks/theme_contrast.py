#!/usr/bin/env python3
"""Check explicit opaque Material theme token pairs; not pixel-level WCAG conformance."""
import argparse
import json
import re
from pathlib import Path


PAIRS = {
    "onPrimary": "primary", "onPrimaryContainer": "primaryContainer",
    "onSecondary": "secondary", "onSecondaryContainer": "secondaryContainer",
    "onTertiary": "tertiary", "onTertiaryContainer": "tertiaryContainer",
    "onBackground": "background", "onSurface": "surface",
    "onSurfaceVariant": "surfaceVariant", "onError": "error",
    "onErrorContainer": "errorContainer",
}


def rgb_hex(raw: str) -> tuple[int, int, int]:
    if re.fullmatch(r"[0-9a-fA-F]{8}", raw) is None or raw[:2].upper() != "FF":
        raise ValueError("expected explicit opaque ARGB color")
    return tuple(int(raw[i:i + 2], 16) for i in (2, 4, 6))


def luminance(rgb: tuple[int, int, int]) -> float:
    def linear(n: int) -> float:
        x = n / 255
        return x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4
    return sum(c * linear(x) for c, x in zip((0.2126, 0.7152, 0.0722), rgb))


def ratio(a: tuple[int, int, int], b: tuple[int, int, int]) -> float:
    lo, hi = sorted((luminance(a), luminance(b)))
    return (hi + 0.05) / (lo + 0.05)


def audit(app: Path) -> list[dict]:
    palette_text = (app / "DikoraDesignSystem.kt").read_text(encoding="utf-8")
    theme = (app / "DikoraTheme.kt").read_text(encoding="utf-8")
    palette_pattern = r"object DikoraPalette \{(?P<body>.*?)^\}"
    palette_body = re.search(palette_pattern, palette_text, flags=re.M | re.S)
    if palette_body is None:
        raise ValueError("palette structure changed")
    palette = dict(re.findall(r"^\s*val (\w+) = Color\(0x([0-9A-Fa-f]{8})\)", palette_body["body"], flags=re.M))

    def read_color(expr: str) -> tuple[int, int, int]:
        if expr == "Color.White":
            return (255, 255, 255)
        match = re.fullmatch(r"Color\(0x([0-9a-fA-F]{8})\)", expr)
        if match:
            return rgb_hex(match[1])
        if expr.startswith("DikoraPalette."):
            name = expr.removeprefix("DikoraPalette.")
            if name in palette:
                return rgb_hex(palette[name])
        raise ValueError("unsupported or missing token " + expr)

    rows = []
    for mode in ("Light", "Dark"):
        rx = rf"private val {mode}Colors = \w+ColorScheme\(\n(.*?)^\)"
        body = re.search(rx, theme, flags=re.M | re.S)
        if body is None:
            raise ValueError("explicit theme structure changed")
        values = dict(re.findall(r"^\s*(\w+)\s*=\s*([^,\n]+),?\s*$", body[1], flags=re.M))
        for fg, bg in PAIRS.items():
            value = ratio(read_color(values[fg].strip()), read_color(values[bg].strip()))
            rows.append({"theme": mode.lower(), "foreground": fg, "background": bg,
                         "ratio": round(value, 3), "normal_text_4_5": value >= 4.5})
    return rows


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("theme_dir", type=Path)
    a = p.parse_args()
    rows = audit(a.theme_dir)
    fails = sum(not row["normal_text_4_5"] for row in rows)
    print(json.dumps({"checked": len(rows), "below_4_5": fails, "pairs": rows}, ensure_ascii=False, indent=2))
    if fails:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
