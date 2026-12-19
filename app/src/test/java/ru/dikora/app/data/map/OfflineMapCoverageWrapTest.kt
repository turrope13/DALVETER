package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class OfflineMapCoverageWrapTest {
    private val chukotka = OfflineMapCoverage(64.0, 170.0, 68.0, -170.0)

    @Test fun wrappingHeaderIsValidShortPacificArc() {
        assertTrue(chukotka.valid)
        assertTrue(chukotka.wrapsDateline)
        assertTrue(chukotka.contains(66.0, 175.0))
        assertTrue(chukotka.contains(66.0, -175.0))
        assertTrue(chukotka.contains(66.0, 180.0))
        assertTrue(chukotka.contains(66.0, -180.0))
        assertFalse(chukotka.contains(66.0, 0.0))
        assertEquals(180.0, kotlin.math.abs(chukotka.centralLongitude()), 0.0)
    }

    @Test fun wrappingSeamKeepsSavedDatelineNotation() {
        val east = PlaceCoordinates(66.0, 180.0)
        val west = PlaceCoordinates(66.0, -180.0)
        assertEquals(east, chukotka.rendererCoordinates(east))
        assertEquals(west, chukotka.rendererCoordinates(west))
    }

    @Test fun invertedEuropeanBoxStaysInvalid() {
        assertFalse(OfflineMapCoverage(50.0, 40.0, 60.0, 30.0).valid)
        assertFalse(OfflineMapCoverage(50.0, 40.0, 60.0, 30.0).wrapsDateline)
    }

    @Test fun datelineRouteIsInsideWrappingHeader() {
        val stops = listOf(
            RouteStop("a", "a", PlaceCoordinates(66.0, 179.4)),
            RouteStop("b", "b", PlaceCoordinates(66.0, -179.4)),
        )
        val legs = assessRouteLegCoverage(stops, false, chukotka)
        assertEquals(1, legs.sampledInside)
        assertEquals(0, legs.sampledOutside)
        assertEquals(0, legs.unknown)
    }

    @Test fun linearHeaderAloneDoesNotBecomeAPacificWrap() {
        val header = coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        assertTrue(header.valid)
        assertFalse(header.wrapsDateline)
        assertTrue(header.contains(66.0, 0.0))
        val unknownTiles = coverageFromHeaderAndTiles(header) { _, _ -> null }
        assertFalse(unknownTiles.wrapsDateline)
        assertTrue(unknownTiles.contains(66.0, 0.0))
    }

    @Test fun wideMapsStayLinearWhenGapTilesExist() {
        val widePacific = coverageFromLinearHeaderBounds(20.0, -170.0, 70.0, 170.0)
        val kept = coverageFromHeaderAndTiles(widePacific) { _, lon -> kotlin.math.abs(lon) < 90.0 }
        assertFalse(kept.wrapsDateline)
        assertTrue(kept.contains(55.0, 0.0))
        val northPacific = coverageFromLinearHeaderBounds(30.0, -125.0, 60.0, 150.0)
        val north = coverageFromHeaderAndTiles(northPacific, PlaceCoordinates(37.8, -122.4)) { _, _ -> true }
        assertFalse(north.wrapsDateline)
        val russia = coverageFromLinearHeaderBounds(50.0, 20.0, 70.0, 180.0)
        assertFalse(coverageFromHeaderAndTiles(russia) { _, _ -> false }.wrapsDateline)
        val world = coverageFromLinearHeaderBounds(-85.0, -180.0, 85.0, 180.0)
        assertFalse(coverageFromHeaderAndTiles(world) { _, _ -> false }.wrapsDateline)
        val europeToChukotka = coverageFromLinearHeaderBounds(40.0, -10.0, 70.0, 180.0)
        assertFalse(coverageFromHeaderAndTiles(europeToChukotka) { _, _ -> false }.wrapsDateline)
    }

    @Test fun tileReadErrorsAreUnknownNotEmpty() {
        val header = coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        val erred = coverageFromHeaderAndTiles(header) { _, lon ->
            if (kotlin.math.abs(lon) < 90.0) null else true
        }
        assertFalse(erred.wrapsDateline)
        assertTrue(erred.contains(66.0, 0.0))
    }

    @Test fun shortWrapRequiresMissingGapTileAndPresentSeamTile() {
        val header = coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        val wrap = coverageFromHeaderAndTiles(header) { _, lon -> kotlin.math.abs(lon) >= 170.0 }
        assertTrue(wrap.wrapsDateline)
        assertFalse(wrap.contains(66.0, 0.0))
        assertTrue(wrap.contains(66.0, 175.0))
        val startInGap = coverageFromHeaderAndTiles(header, PlaceCoordinates(66.0, 0.0)) { _, lon ->
            kotlin.math.abs(lon) >= 170.0
        }
        assertFalse(startInGap.wrapsDateline)
    }

    @Test fun verificationProbeUsesCoveredArcNotThePacificGap() {
        val probe = mapVerificationProbe(chukotka, PlaceCoordinates(0.0, 0.0), 22, 6, 12)
        assertEquals(66.0, probe!!.point.latitude, 0.0)
        assertEquals(180.0, kotlin.math.abs(probe.point.longitude), 0.0)
        assertEquals(12, probe.zoom)
        val fallback = mapVerificationProbe(chukotka, null, null, 6, 12)
        assertEquals(180.0, kotlin.math.abs(fallback!!.point.longitude), 0.0)
        assertTrue(chukotka.contains(fallback.point.latitude, fallback.point.longitude))
    }

    @Test fun linearPacificHeaderDoesNotCountGapPlacesAsCovered() {
        val linear = OfflineMapCoverage(64.0, -170.0, 68.0, 170.0)
        assertFalse(linear.wrapsDateline)
        val meridian = ru.dikora.app.data.PlaceEntry("in", "Меридиан", "", 1L, latitude = 66.0, longitude = 0.0)
        val gap = ru.dikora.app.data.PlaceEntry("gap", "Разрыв", "", 1L, latitude = 66.0, longitude = 175.0, isFavorite = true)
        val linearCount = savedPlaceCoverage(listOf(meridian, gap), linear)
        assertEquals(1, linearCount.inside)
        assertEquals(1, linearCount.outside)
        assertEquals(1, linearCount.favoritesOutside)
        val wrapCount = savedPlaceCoverage(listOf(meridian, gap), chukotka)
        assertEquals(1, wrapCount.inside)
        assertEquals(1, wrapCount.outside)
        assertEquals(0, wrapCount.favoritesOutside)
    }
}
