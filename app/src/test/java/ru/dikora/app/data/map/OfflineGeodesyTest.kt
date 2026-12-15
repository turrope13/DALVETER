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
    @Test fun destinationRejectsInvalidInputs() {
        val origin = PlaceCoordinates(55.0,37.0)
        assertEquals(origin,OfflineGeodesy.destination(origin,360.0,0.0))
        assertNull(OfflineGeodesy.destination(origin,Double.NaN,100.0))
        assertNull(OfflineGeodesy.destination(origin,0.0,-100.0))
        assertNull(OfflineGeodesy.destination(PlaceCoordinates(90.0,0.0),0.0,100.0))
    }
}
