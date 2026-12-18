# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## CI

Super Lab `50356443039` on `5d2d090`: **FAILURE** — compile: Mapsforge `Tile` wants `int` indices; `longitudeToTileX`/`latitudeToTileY` (0.25.0) return `int`. Lambda used `Long`. Same bug remains on `9c0847b` (`50357518988`).

## This batch

- `mapsforgeTilePresent(zoom: Byte, tileX: Int, tileY: Int)` matches Mapsforge 0.25 `Tile(int, int, byte, int)`.

No APK/`main`.
