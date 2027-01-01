package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

/** Only synthetic coordinates: no device location or network involved. */
class V328GfsGpsCellTest {
    @Test fun nearestQuarterCellDropsRawPrecision() {
        val cell = WeatherGpsCell.fromGfsCoordinates(58.590123,49.669987)
        assertNotNull("GFS coarse cell must be available",cell)
        val coarse=cell!!
        assertEquals("58.50",coarse.latitudeKey)
        assertEquals("49.75",coarse.longitudeKey)
        assertEquals("gfs_gps_cell_58.50_49.75",coarse.id)
        assertEquals(58.5,coarse.location(1).latitude!!,0.0)
        assertEquals(49.75,coarse.location(1).longitude!!,0.0)
    }

    @Test fun sameCoordinateDoesNotReuseMetCellIdentity() {
        val model = WeatherGpsCell.fromGfsCoordinates(55.75,37.50)
        val met = WeatherGpsCell.fromCoordinates(55.75,37.50)
        assertNotNull(model)
        assertNotNull(met)
        assertNotEquals("Providers must have distinct cell identities",met,model)
        assertEquals("met_gps_cell_55.75_37.50",met!!.id)
        assertEquals("gfs_gps_cell_55.75_37.50",model!!.id)
    }

    @Test fun antimeridianAndSignedZeroAreCanonical() {
        val east=WeatherGpsCell.fromGfsCoordinates(0.01,179.99)
        val west=WeatherGpsCell.fromGfsCoordinates(-0.01,-180.0)
        assertNotNull(east)
        assertEquals(west,east)
        val actual=east!!
        assertEquals("0.00",actual.latitudeKey)
        assertEquals("-180.00",actual.longitudeKey)
        val south=WeatherGpsCell.fromGfsCoordinates(-55.63,-37.62)
        assertNotNull(south)
        val negative=south!!
        assertEquals("-55.75",negative.latitudeKey)
        assertEquals("-37.50",negative.longitudeKey)
    }

    @Test fun invalidInputNeverBecomesACell() {
        for ((lat,lon) in listOf(Double.NaN to 0.0,0.0 to Double.POSITIVE_INFINITY,
            90.01 to 0.0,-90.01 to 0.0,0.0 to 180.01,0.0 to -180.01)) {
            assertNull(WeatherGpsCell.fromGfsCoordinates(lat,lon))
        }
    }
}
