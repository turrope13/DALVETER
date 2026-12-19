package ru.dikora.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.model.DisplayModel
import org.mapsforge.map.model.MapViewPosition
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.OfflineMapCoverage
import ru.dikora.app.data.map.rendererCoordinates

class OfflineDatelineRendererTest {
    private val east = OfflineMapCoverage(60.0, 170.0, 70.0, 180.0)
    private val west = OfflineMapCoverage(60.0, -180.0, 70.0, -170.0)

    @Test fun eastMapCentersAtDatelineRatherThanOppositeBound() {
        val saved = PlaceCoordinates(65.0, -180.0)
        assertTrue(east.contains(saved.latitude, saved.longitude))
        assertEquals(180.0, rendererCenter(east, saved).longitude, 0.0)
        assertEquals(-180.0, saved.longitude, 0.0)
    }

    @Test fun westMapCentersAtDatelineRatherThanOppositeBound() {
        val saved = PlaceCoordinates(65.0, 180.0)
        assertTrue(west.contains(saved.latitude, saved.longitude))
        assertEquals(-180.0, rendererCenter(west, saved).longitude, 0.0)
        assertEquals(180.0, saved.longitude, 0.0)
    }

    @Test fun savedClusterProjectsToSameEdgeAsCameraWithoutRewritingItsPoints() {
        val points = listOf(
            MapPlacePoint("fixture-east-a", "A", PlaceCoordinates(65.0, 180.0), PlaceCategory.OTHER, false),
            MapPlacePoint("fixture-east-b", "B", PlaceCoordinates(65.0, -180.0), PlaceCategory.OTHER, true),
        )
        val cluster = PlaceOverlayProvider.clusterPoints(points).single()
        assertEquals(-180.0, cluster.center.longitude, 0.0)
        val projected = east.rendererCoordinates(cluster.center)
        val mapSize = 256L
        assertEquals(256.0, MercatorProjection.longitudeToPixelX(projected.longitude, mapSize), 0.0)
        assertEquals(points, cluster.points)
    }

    @Test fun wrappingPacificHeaderCannotBeAMapsforgeBoundingBox() {
        val headerWrap = OfflineMapCoverage(64.0, 170.0, 68.0, -170.0)
        assertTrue(headerWrap.wrapsDateline)
        try {
            BoundingBox(headerWrap.minLatitude, headerWrap.minLongitude, headerWrap.maxLatitude, headerWrap.maxLongitude)
            throw AssertionError("Mapsforge BoundingBox must reject wrapping longitude")
        } catch (_: IllegalArgumentException) {
        }
        val stored = BoundingBox(64.0, -170.0, 68.0, 170.0)
        assertTrue(stored.contains(LatLong(66.0, 0.0)))
        val header = ru.dikora.app.data.map.coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        assertFalse(header.wrapsDateline)
        assertTrue(header.contains(66.0, 0.0))
        val occupancyWrap = ru.dikora.app.data.map.coverageFromHeaderAndTiles(header) { _, lon -> kotlin.math.abs(lon) >= 170.0 }
        assertTrue(occupancyWrap.wrapsDateline)
        assertFalse(occupancyWrap.contains(66.0, 0.0))
        val wide = ru.dikora.app.data.map.coverageFromHeaderAndTiles(header) { _, lon -> kotlin.math.abs(lon) < 90.0 }
        assertFalse(wide.wrapsDateline)
        assertTrue(wide.contains(66.0, 0.0))
    }

    @Test fun ordinaryOutOfCoverageAndWorldCoordinatesAreNotRewritten() {
        assertEquals(PlaceCoordinates(65.0, 175.0), east.rendererCoordinates(PlaceCoordinates(65.0, 175.0)))
        assertEquals(PlaceCoordinates(65.0, -175.0), east.rendererCoordinates(PlaceCoordinates(65.0, -175.0)))
        assertEquals(PlaceCoordinates(58.0, -180.0), east.rendererCoordinates(PlaceCoordinates(58.0, -180.0)))
        val world = OfflineMapCoverage(-90.0, -180.0, 90.0, 180.0)
        for (lon in listOf(-180.0, 180.0)) {
            val original = PlaceCoordinates(65.0, lon)
            assertEquals(original, world.rendererCoordinates(original))
        }
    }

    private fun rendererCenter(bounds: OfflineMapCoverage, requested: PlaceCoordinates): LatLong {
        val renderer = MapViewPosition(DisplayModel())
        try {
            renderer.mapLimit = BoundingBox(bounds.minLatitude, bounds.minLongitude,
                bounds.maxLatitude, bounds.maxLongitude)
            val coordinates = bounds.rendererCoordinates(requested)
            renderer.center = LatLong(coordinates.latitude, coordinates.longitude)
            return renderer.center
        } finally {
            renderer.destroy()
        }
    }
}
