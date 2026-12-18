# DALVETER latest checkpoint

**Дата:** 2026-12-18  
**Ветка:** `arena/f693796a-dalveter`  
**PR:** https://github.com/turrope13/DALVETER/pull/436

## CI

Super Lab Android `50351938261` on `b342a58`: **FAILURE** (remainder). Compose-sensitive passed. Mapsforge `BoundingBox` rejects wrapping longitudes; the b342a58 test constructed that box.

## This working tree (unpushed until Super Lab on `b342a58` finishes)

- Mapsforge linear min/max of Pacific points (`-170…170`) reinterpreted as short wrap (`170…-170`); world and Europe–Chukotka stay linear.
- Binary Mapsforge header bbox reader (magic, version, microdegrees) without opening MapFile/tiles.
- Nearby search, offline coordinate index ±180, personal-track Chukotka hop.
- Planner readiness: unresolved kits cannot be 100%.
- Astronomy copy: NOAA / mean synodic approximation, not an ephemeris.

No APK/`main`. llama.cpp/RAM untouched.
