# Tile errors are not empty coverage

`readMapData` throwing (I/O, corrupt block) was collapsed to `false` via `runCatching.getOrNull() != null`. That treated a failed read as a confirmed empty tile and could flip a wide map into a Pacific wrap.

Occupancy is now `true` / `false` / `null`. Exceptions become `null`. Wrap requires every gap sample empty and every seam sample present across min/mid/max latitude. Any unknown sample keeps the linear header. Samples are not a census of the file.
