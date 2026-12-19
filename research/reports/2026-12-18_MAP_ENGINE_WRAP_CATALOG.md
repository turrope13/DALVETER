# Map engine wrap: catalog, probe, Mapsforge limit

Wrapping Pacific `OfflineMapCoverage` (Chukotka 170°…−170°) was valid in coverage math after `1c1a031`, but import, catalog reload, tile probe and Mapsforge camera limit still treated longitude as a linear interval.

## Defects

1. **Import** required `minLongitude <= maxLongitude`, so a wrapping Mapsforge header could not enter the catalog.
2. **catalog.properties** rejected `maxLon < minLon` on reload (`maxLon !in minLon..180.0`).
3. **mapVerificationProbe** averaged min/max longitude → 0° (Moscow gap) for Chukotka, so the diagnostic tile read missed the file.
4. **setMapLimit(opened.boundingBox())** uses Mapsforge `BoundingBox.contains`, which is `minLon…maxLon` linear. For 170°…−170° that interval is empty; the camera would clamp incorrectly. Wrapping layers no longer set that limit.

## Tests

- `OfflineMapCoverageWrapTest.verificationProbeUsesCoveredArcNotThePacificGap`
- `OfflineDatelineRendererTest.wrappingPacificHeaderIsNotALinearMapsforgeLimit`
- host `test_map_wrap_contract.py`, `MapFieldChecks`, `MapVerificationProbeChecks`

Moon illuminated fraction shares the 1900–2100 synodic gate; it is geometric, not weather or safety.
