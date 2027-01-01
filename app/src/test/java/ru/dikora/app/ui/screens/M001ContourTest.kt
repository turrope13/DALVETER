package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteAreaResult

class M001ContourTest {
    @Test fun crossedDatelinePolygonHasNoReportedArea() {
        val a = PlaceCoordinates(66.0, 179.99)
        val b = PlaceCoordinates(66.01, -179.99)
        val c = PlaceCoordinates(66.01, 179.99)
        val d = PlaceCoordinates(66.0, -179.99)
        val start = MapMeasureDraft(active = true).add(a)
        val crossed = start.add(b).add(c).add(d)
        assertEquals(RouteAreaResult.Unavailable(RouteAreaResult.Reason.OPEN), crossed.area())
        assertEquals(RouteAreaResult.Unavailable(RouteAreaResult.Reason.SELF_INTERSECTION), crossed.close().area())
        assertTrue(start.add(c).add(b).add(d).close().area() is RouteAreaResult.Measured)
    }
}
