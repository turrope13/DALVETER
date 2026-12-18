# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## CI

Super Lab Android `50349392859` on `1c1a031`: **SUCCESS**. Prior Super Lab `50346902767` on `9092dbb`: SUCCESS.

## MAP & NAV / WEATHER this cycle

Wrapping Pacific headers now reach the Mapsforge engine path, not only coverage math:

- Catalog import and persisted index accept short wrapping arcs via `OfflineMapCoverage.valid` (no linear `minLon <= maxLon`).
- Tile verification probe and initial camera use `centralLongitude()` so Chukotka is not probed at 0°.
- Wrapping Mapsforge layers skip linear `setMapLimit` (Mapsforge `BoundingBox.contains` is a non-wrapping interval).
- Approximate moon illuminated fraction from the same synodic gate as phase.

Host wrap contract extended. No APK/`main`. llama.cpp RAM gates unchanged.
