# DALVETER UNIFIED 007 — cache and map reliability

Base: UNIFIED 006.

## Weather
`MetCacheTransaction` operates on the snapshot under the storage lock. A request passes its expected forecast and location; conflicts are rejected. The metadata is optional and is stored with the payload in one JSON preference value. Legacy rows remain readable; a 304 requires matching old metadata and changes only validUntil. Existing location move/deletion drops its forecast, including metadata. `commitMetResponse` is an internal integration seam and is not called by the default disabled provider. No transport, durable backoff or actual consent mechanism is enabled. SharedPreferences physical durability and actual device concurrency have not been tested. The two new Robolectric tests are not executed.

## Map
Removal is index-first and attempts rollback when file unlink fails. A crash between commit and deletion can leave an orphan; no claim of cross-file atomicity. Existing verification guard remains.

## Design
Original wifi_off, error, lock vectors; offline center and permissions panel use theme tint. No new permissions, data schema version or dependencies.

## Verification
380 host scenarios and 68 vector checks. Android not compiled. Catalogue editorial status unchanged. No spend or GitHub.
