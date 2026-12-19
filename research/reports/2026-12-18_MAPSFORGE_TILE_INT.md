# Mapsforge 0.25 tile indices are int

Pinned `org.mapsforge:mapsforge-core:0.25.0`:

- `MercatorProjection.longitudeToTileX(double, byte) -> int`
- `MercatorProjection.latitudeToTileY(double, byte) -> int`
- `Tile(int tileX, int tileY, byte zoomLevel, int tileSize)`

`mapsforgeTilePresent` used `Long` for X/Y, so Kotlin passed `Int` into a `Long` lambda parameter and then `Long` into `Tile`. Super Lab `50356443039` failed both JVM shards on those four type errors.
