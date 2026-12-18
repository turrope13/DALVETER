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

    @Test fun mapsforgeLinearMinMaxOfPacificPointsBecomesShortWrap() {
        val coverage = coverageFromLinearHeaderBounds(64.0, -170.0, 68.0, 170.0)
        assertTrue(coverage.valid)
        assertTrue(coverage.wrapsDateline)
        assertTrue(coverage.contains(66.0, 175.0))
        assertTrue(coverage.contains(66.0, -175.0))
        assertFalse(coverage.contains(66.0, 0.0))
        val russia = coverageFromLinearHeaderBounds(50.0, 20.0, 70.0, 180.0)
        assertTrue(russia.valid)
        assertFalse(russia.wrapsDateline)
        assertTrue(russia.contains(60.0, 40.0))
        val world = coverageFromLinearHeaderBounds(-85.0, -180.0, 85.0, 180.0)
        assertTrue(world.valid)
        assertFalse(world.wrapsDateline)
        assertTrue(world.contains(66.0, 0.0))
        val europeToChukotka = coverageFromLinearHeaderBounds(40.0, -10.0, 70.0, 180.0)
        assertFalse(europeToChukotka.wrapsDateline)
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
}
