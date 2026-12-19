package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.datastore.MapReadResult
import org.mapsforge.map.datastore.PointOfInterest
import org.mapsforge.map.datastore.Way

class OfflineMapTileDiagnosticTest {
    @Test fun noResultKeepsHeaderOnly() {
        assertEquals(OfflineMapState.RENDERER_OPENED, mapTileDiagnosticState(null))
    }

    @Test fun emptyReadResultKeepsHeaderOnly() {
        assertEquals(OfflineMapState.RENDERER_OPENED, mapTileDiagnosticState(MapReadResult()))
    }

    @Test fun waterOnlyCountsAsDataNotPixelEvidence() {
        assertEquals(
            OfflineMapState.RENDER_VERIFIED,
            mapTileDiagnosticState(MapReadResult().apply { isWater = true }),
        )
    }

    @Test fun pointGeometryCountsAsData() {
        val result = MapReadResult().apply {
            pois.add(PointOfInterest(0, emptyList(), LatLong(0.1, 0.1)))
        }
        assertEquals(OfflineMapState.RENDER_VERIFIED, mapTileDiagnosticState(result))
    }

    @Test fun wayGeometryCountsAsData() {
        val result = MapReadResult().apply {
            ways.add(Way(0, emptyList(), arrayOf(arrayOf(LatLong(0.0, 0.0), LatLong(0.1, 0.1))), null))
        }
        assertEquals(OfflineMapState.RENDER_VERIFIED, mapTileDiagnosticState(result))
    }
}
