package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates

class CoordinateDecimalRoundTripTest {
    private val tiny = "0." + "0".repeat(330) + "1"

    @Test fun nonzeroManualCoordinateCannotBecomeZero() {
        assertTrue(CoordinateValidator.parse(tiny.replace('.', ','), "1") is CoordinateInputResult.Invalid)
        assertTrue(CoordinateValidator.parse("1", "-$tiny") is CoordinateInputResult.Invalid)
        assertEquals(CoordinateInputResult.Valid(PlaceCoordinates(-0.0, 0.0)),
            CoordinateValidator.parse("-0", "0"))
        assertEquals(CoordinateInputResult.Valid(PlaceCoordinates(Double.MIN_VALUE, 0.0)),
            CoordinateValidator.parse("0." + "0".repeat(323) + "5", "0"))
    }

    @Test fun nonzeroGpxCoordinateCannotBecomeZeroInRouteOrPreview() {
        fun gpx(lat: String) = """
            <gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1">
              <trk><trkseg><trkpt lat="$lat" lon="1"/><trkpt lat="3" lon="4"/></trkseg></trk>
            </gpx>
        """.trimIndent().encodeToByteArray()
        assertTrue(runCatching { decodeRouteGpx(gpx(tiny)) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { previewTrackGpx(gpx(tiny)) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0.0, decodeRouteGpx(gpx("0")).points.first().coordinates.latitude, 0.0)
        assertEquals(0.0, previewTrackGpx(gpx("0")).tracks.first().segments.first().first().latitude, 0.0)
    }

    @Test fun nonzeroKmlCoordinateCannotBecomeZero() {
        fun kml(lon: String) = """
            <kml xmlns="http://www.opengis.net/kml/2.2">
              <Placemark><LineString><coordinates>$lon,1 3,4</coordinates></LineString></Placemark>
            </kml>
        """.trimIndent().encodeToByteArray()
        assertTrue(runCatching { decodeRouteKml(kml(tiny)) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(PlaceCoordinates(1.0, 0.0), decodeRouteKml(kml("0")).points.first())
    }
}
