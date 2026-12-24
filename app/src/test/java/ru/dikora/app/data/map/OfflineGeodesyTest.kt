package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import org.junit.Assert.*
import org.junit.Test

class OfflineGeodesyTest {
    @Test fun eastwardEquatorialLeg() {
        val leg = OfflineGeodesy.leg(PlaceCoordinates(0.0,0.0), PlaceCoordinates(0.0,1.0))!!
        assertEquals(111195.0, leg.meters, 2.0)
        assertEquals(90.0, leg.bearingDegrees!!, 0.001)
        assertEquals("В", OfflineGeodesy.cardinalDirection(90.0))
    }
    @Test fun antimeridianUsesShortArc() {
        val leg = OfflineGeodesy.leg(PlaceCoordinates(0.0,179.0), PlaceCoordinates(0.0,-179.0))!!
        assertEquals(222390.0, leg.meters, 2.0)
        assertEquals(90.0, leg.bearingDegrees!!, 0.001)
    }
    @Test fun coincidentAndAntipodalBearingsAreUndefined() {
        val origin = PlaceCoordinates(0.0,0.0)
        assertNull(OfflineGeodesy.leg(origin, origin)!!.bearingDegrees)
        assertNull(OfflineGeodesy.leg(origin, PlaceCoordinates(0.0,180.0))!!.bearingDegrees)
    }
    @Test fun equalPolesAndAntimeridianRepresentSamePoint() {
        for (lat in listOf(-90.0, 90.0)) {
            val leg = OfflineGeodesy.leg(PlaceCoordinates(lat, -45.0), PlaceCoordinates(lat, 135.0))!!
            assertEquals(0.0, leg.meters, 0.0)
            assertNull(leg.bearingDegrees)
        }
        val leg = OfflineGeodesy.leg(PlaceCoordinates(15.0, -180.0), PlaceCoordinates(15.0, 180.0))!!
        assertEquals(0.0, leg.meters, 0.0)
        assertNull(leg.bearingDegrees)
    }

    @Test fun tinyLongitudeDifferenceIsNotLostByWrapping() {
        val leg = OfflineGeodesy.leg(PlaceCoordinates(0.0, 0.0), PlaceCoordinates(0.0, 1e-14))!!
        assertTrue(leg.meters > 0.0)
    }

    @Test fun invalidCoordinateRejectsEntireDistance() {
        assertNull(OfflineGeodesy.waypointDistance(listOf(PlaceCoordinates(0.0, 0.0),
            PlaceCoordinates(0.0, 1.0), PlaceCoordinates(91.0, 0.0))))
        assertNull(OfflineGeodesy.waypointDistance(listOf(PlaceCoordinates(0.0, 0.0))))
    }
    @Test fun waypointDistanceAddsLegs() {
        assertEquals(222390.0, OfflineGeodesy.waypointDistance(listOf(
            PlaceCoordinates(0.0,0.0), PlaceCoordinates(0.0,1.0), PlaceCoordinates(0.0,2.0)
        ))!!, 2.0)
        assertNull(OfflineGeodesy.waypointDistance(emptyList()))
    }
    @Test fun projectedDestinationCrossesAntimeridian() {
        val origin = PlaceCoordinates(0.0,179.5)
        val target = OfflineGeodesy.destination(origin,90.0,111195.08)!!
        assertEquals(-179.5,target.longitude,0.00001)
        assertEquals(111195.08,OfflineGeodesy.leg(origin,target)!!.meters,0.01)
    }
    @Test fun chukotkaBeringUsesShortPacificArc() {
        val provideniya = PlaceCoordinates(64.42, -173.23)
        val lavrentiya = PlaceCoordinates(65.58, -171.0)
        val anadyr = PlaceCoordinates(64.73, 177.51)
        val bering = OfflineGeodesy.leg(anadyr, provideniya)!!
        assertTrue(bering.meters < 700_000.0)
        assertTrue(bering.bearingDegrees!! in 40.0..120.0)
        val local = OfflineGeodesy.leg(provideniya, lavrentiya)!!
        assertTrue(local.meters in 80_000.0..200_000.0)
        val wrapping = OfflineMapCoverage(62.0, 170.0, 68.0, -170.0)
        assertTrue(wrapping.valid && wrapping.wrapsDateline)
        assertTrue(wrapping.contains(anadyr.latitude, anadyr.longitude))
        assertTrue(wrapping.contains(provideniya.latitude, provideniya.longitude))
        assertFalse(wrapping.contains(55.75, 37.62))
        assertEquals(180.0, kotlin.math.abs(wrapping.centralLongitude()), 0.0)
    }

    @Test fun invertedLongitudeBoxIsNotAPacificMap() {
        assertFalse(OfflineMapCoverage(50.0, 40.0, 60.0, 30.0).valid)
    }

    @Test fun polygonAreaMatchesSphericalQuadrangleOnEquator() {
        // 1°×1° quadrangle on the equator: exact spherical area = R²·Δλ·(sin φ2 − sin φ1).
        val points = listOf(
            PlaceCoordinates(0.0, 0.0),
            PlaceCoordinates(0.0, 1.0),
            PlaceCoordinates(1.0, 1.0),
            PlaceCoordinates(1.0, 0.0),
        )
        val expected = 6_371_008.8 * 6_371_008.8 * Math.toRadians(1.0) * Math.sin(Math.toRadians(1.0))
        val area = OfflineGeodesy.polygonAreaMeters2(points)
        assertNotNull(area)
        assertEquals(expected, area!!, expected * 0.001)
        assertNull(OfflineGeodesy.polygonAreaMeters2(points.take(2)))
        val perimeter = OfflineGeodesy.closedPerimeterMeters(points)
        assertNotNull(perimeter)
        assertTrue(perimeter!! > 400_000.0)
    }

    @Test fun polygonAreaHandlesTrickyShapes() {
        // Equatorial rectangle 2°×1° (exact spherical): R²·Δλ·(sinφ2−sinφ1).
        val rect = listOf(
            PlaceCoordinates(0.0, 0.0), PlaceCoordinates(0.0, 2.0),
            PlaceCoordinates(1.0, 2.0), PlaceCoordinates(1.0, 0.0),
        )
        val expectedRect = 6_371_008.8 * 6_371_008.8 * Math.toRadians(2.0) * Math.sin(Math.toRadians(1.0))
        assertEquals(expectedRect, OfflineGeodesy.polygonAreaMeters2(rect)!!, expectedRect * 0.001)

        // Reversed winding must yield the same magnitude.
        val reversedRect = rect.reversed()
        assertEquals(
            OfflineGeodesy.polygonAreaMeters2(rect)!!,
            OfflineGeodesy.polygonAreaMeters2(reversedRect)!!,
            1.0,
        )

        // Triangle: half of the rectangle's spherical excess on the equator band.
        val triangle = listOf(PlaceCoordinates(0.0, 0.0), PlaceCoordinates(0.0, 2.0), PlaceCoordinates(1.0, 1.0))
        val triArea = OfflineGeodesy.polygonAreaMeters2(triangle)!!
        assertTrue("triangle inside rect", triArea > 0 && triArea < expectedRect)

        // Degenerate: repeated points / collinear → ~zero, still >= 0.
        val degenerate = listOf(PlaceCoordinates(10.0, 10.0), PlaceCoordinates(10.0, 10.0), PlaceCoordinates(10.0, 10.0))
        val zero = OfflineGeodesy.polygonAreaMeters2(degenerate)!!
        assertTrue("degenerate near zero", zero < 1.0)

        // High latitude: small polygon, area must remain positive and small.
        val polar = listOf(
            PlaceCoordinates(78.0, 15.0), PlaceCoordinates(78.0, 16.0),
            PlaceCoordinates(79.0, 16.0), PlaceCoordinates(79.0, 15.0),
        )
        val polarArea = OfflineGeodesy.polygonAreaMeters2(polar)!!
        assertTrue("polar area positive", polarArea > 1e6 && polarArea < expectedRect)

        // Antimeridian crossing: longitudes wrap; magnitude must be sane (not ~half the globe).
        val antimeridian = listOf(
            PlaceCoordinates(0.0, 179.0), PlaceCoordinates(0.0, -179.0),
            PlaceCoordinates(1.0, -179.0), PlaceCoordinates(1.0, 179.0),
        )
        val amArea = OfflineGeodesy.polygonAreaMeters2(antimeridian)!!
        val expectedAm = 6_371_008.8 * 6_371_008.8 * Math.toRadians(2.0) * Math.sin(Math.toRadians(1.0))
        assertEquals("antimeridian short arc", expectedAm, amArea, expectedAm * 0.01)

        // Fewer than three points: no fabricated area.
        assertNull(OfflineGeodesy.polygonAreaMeters2(rect.take(2)))
        assertNull(OfflineGeodesy.polygonAreaMeters2(emptyList()))
    }

    @Test fun measureChainMatchesSumOfLegsForThreePoints() {
        // Map measure ruler scenario (ЭТАП016 §11): tap-added waypoints chain
        val a = PlaceCoordinates(64.7333, 177.5000)
        val b = PlaceCoordinates(64.8000, 177.6000)
        val c = PlaceCoordinates(64.8500, 177.5500)
        val chain = OfflineGeodesy.waypointDistance(listOf(a, b, c))
        val legAb = OfflineGeodesy.leg(a, b)?.meters
        val legBc = OfflineGeodesy.leg(b, c)?.meters
        requireNotNull(chain); requireNotNull(legAb); requireNotNull(legBc)
        assertEquals(legAb + legBc, chain, 0.001)
        assertTrue(chain > 0.0)
    }

    @Test fun destinationRejectsInvalidInputs() {
        val origin = PlaceCoordinates(55.0,37.0)
        assertEquals(origin,OfflineGeodesy.destination(origin,360.0,0.0))
        assertNull(OfflineGeodesy.destination(origin,Double.NaN,100.0))
        assertNull(OfflineGeodesy.destination(origin,0.0,-100.0))
        assertNull(OfflineGeodesy.destination(PlaceCoordinates(90.0,0.0),0.0,100.0))
    }
}
