# Wrap only with tile evidence

A Mapsforge header is always a linear min/max. Treating `-170…170` as Chukotka without occupancy turns ordinary wide maps into a false Pacific wrap.

`coverageFromHeaderAndTiles` keeps the linear header unless a diagnostic tile in the linear gap is **absent** and a tile on the complementary short arc is **present**. Unknown tiles, a start point in the gap, or a tile at 0° keep the wide map.

Negative cases: Russia `20…180`, world `-180…180`, Europe `-10…180`, north Pacific `-125…150` with a California start, and `-170…170` with a gap tile.

Catalog import and the Mapsforge renderer call `MapFile.offlineCoverageFromHeaderAndTiles()` (two `readMapData` probes). Header-byte parsing does not wrap.
