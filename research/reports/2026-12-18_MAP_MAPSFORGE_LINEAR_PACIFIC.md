# Mapsforge linear Pacific headers

Mapsforge `BoundingBox` throws if `minLongitude > maxLongitude`. A `.map` extract that contains 175°E and 175°W is stored as linear min/max `-170…170`, which **contains 0°**. Coverage math that copies the raw box treats Moscow as inside a Chukotka file.

`coverageFromLinearHeaderBounds` reinterprets a near-dateline linear span (both |lon| > 90°, span in (180, 360)) as the complementary short wrap. World `-180…180` and Russia `20…180` stay linear. Europe `-10…180` is not rewritten.

`readMapsforgeHeaderCoverage` parses magic + version + four microdegree ints from a header prefix (format of mapsforge RequiredFields). It does not prove tiles exist.

Catalog import and `MapFileInfo.toCoverage()` use the reinterpretation. Wrapping layers still skip linear `setMapLimit`.
