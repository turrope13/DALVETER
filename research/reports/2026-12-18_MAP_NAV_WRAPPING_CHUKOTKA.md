# MAP & NAV — wrapping Pacific headers (Chukotka / Bering)

**Дата:** 2026-12-18

Mapsforge-style boxes with `minLongitude > maxLongitude` were previously `invalid`, so a Chukotka extract (170°E … 170°W) could not own the date line. Coverage treated those headers as unknown.

Now a wrapping header is valid only when the covered arc is ≤ 180°. Inverted Europe (40°E … 30°E) stays invalid. Camera center uses the covered arc, not the average that landed at 0° (Moscow meridian). Dateline-crossing legs inside the wrap are not marked outside.

MODULE LAB: Mapsforge remains the renderer; Organic Maps / BRouter not wholesale-merged. GPS stays GPS_PROVIDER (Android already uses the GNSS constellation behind that provider). Track durability and 50 m / 10 s gates unchanged.

llama.cpp / RAM gates unchanged this cycle.
