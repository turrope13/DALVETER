package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class RouteNavigationEndpointTest {
    private val stops = listOf(
        RouteStop("a", "Старт", PlaceCoordinates(0.0, 0.0)),
        RouteStop("b", "Финиш", PlaceCoordinates(0.0, 0.0004)),
    )

    @Test fun shortMonotoneLegRetainsItsNearestEndpoint() {
        val before = requireNotNull(routeProjection(PlaceCoordinates(0.001, -0.00001), stops, false, 10.0))
        assertEquals(0.0, requireNotNull(before.alongMeters), 0.01)
        val after = requireNotNull(routeProjection(PlaceCoordinates(0.001, 0.00041), stops, false, 10.0))
        assertEquals(0.0, requireNotNull(after.remainingMeters), 0.01)
    }

    @Test fun shortLegAcrossTheAntipodeStillHasTwoCandidates() {
        val projection = requireNotNull(routeProjection(PlaceCoordinates(0.0, -179.9998), stops, false, 10.0))
        assertNull(projection.alongMeters)
        assertNull(projection.remainingMeters)
    }
}
