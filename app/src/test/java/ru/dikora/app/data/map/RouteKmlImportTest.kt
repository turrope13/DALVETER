package ru.dikora.app.data.map

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class RouteKmlImportTest {
    private fun kml(body: String) =
        """<kml xmlns="http://www.opengis.net/kml/2.2">$body</kml>""".toByteArray()
    private fun line(coordinates: String) = "<LineString><coordinates>$coordinates</coordinates></LineString>"
    private fun placemark(coordinates: String) = "<Placemark>${line(coordinates)}</Placemark>"
    private fun rejects(bytes: ByteArray, message: String? = null) {
        val failure = runCatching { decodeRouteKml(bytes) }.exceptionOrNull()
        assertTrue("expected route validation error, got $failure", failure is IllegalArgumentException)
        if (message != null) assertTrue(failure!!.message.orEmpty().contains(message))
    }

    @Test fun capturesNameAndCoordinatesWithoutChangingTheirOrderOrMeaning() {
        val sample = kml("""<Document><name>Обёртка</name><Folder><Placemark id="one"><name>Линия &amp; лес</name>
            <LineString><tessellate>1</tessellate><coordinates>
            180,-12.125,470 -179.8,13.25,-7
            180,-12.125
            </coordinates></LineString></Placemark></Folder></Document>""")
        val draft = decodeRouteKml(sample)
        assertEquals("Линия & лес", draft.title)
        assertEquals(listOf(PlaceCoordinates(-12.125, 180.0), PlaceCoordinates(13.25, -179.8),
            PlaceCoordinates(-12.125, 180.0)), draft.points)
    }

    @Test fun fallbackTitleAndShortLineBoundaries() {
        assertEquals("Маршрут KML", decodeRouteKml(kml(placemark("1,2 2,3"))).title)
        rejects(kml(placemark("1,2")), "минимум две точки")
        rejects(kml(placemark(" ")), "минимум две точки")
        assertEquals(500, decodeRouteKml(kml(placemark("1,2 ".repeat(500)))).points.size)
        rejects(kml(placemark("1,2 ".repeat(501))), "500")
    }

    @Test fun rejectsOutOfRangeBeforeRoundingAndMalformedTuples() {
        listOf("180.00000000000000001,5", "10,-90.00000000000000001", "0,0,NaN",
            "1,2,3,4", "1,2,", "1, 2", "1,2E1").forEach { rejects(kml(placemark("$it 3,4"))) }
    }

    @Test fun doesNotSilentlyPickOneFromSeveralOrFlattenOtherGeometry() {
        val unsupported = "Поддерживается KML 2.2"
        rejects(kml(placemark("1,2 3,4") + placemark("5,6 7,8")), unsupported)
        rejects(kml("<Placemark>${line("1,2 3,4")}${line("5,6 7,8")}</Placemark>"), unsupported)
        rejects(kml("<Placemark><MultiGeometry>${line("1,2 3,4")}</MultiGeometry></Placemark>"), unsupported)
        rejects(kml("<Placemark><Point><coordinates>1,2</coordinates></Point></Placemark>"), unsupported)
        rejects(kml("<Placemark><name>Схема</name></Placemark>"), "не найдена линия")
        rejects(kml("<Placemark><name>Одна</name><name>Другая</name>${line("1,2 3,4")}</Placemark>"), "Дублирование")
        rejects(kml("<Placemark><styleUrl>#blue</styleUrl>${line("1,2 3,4")}</Placemark>"), unsupported)
        rejects("""<kml xmlns="urn:ordinary-test">${placemark("1,2 3,4")}</kml>""".toByteArray(), unsupported)
    }

    @Test fun rejectsPlainNonKmlAndBoundsInput() {
        rejects("<ordinary/>".toByteArray(), "Поддерживается KML 2.2")
        rejects(ByteArray(MAX_ROUTE_DOCUMENT_BYTES + 1), "4 МиБ")
        rejects(kml("<Folder>".repeat(65) + placemark("1,2 3,4") + "</Folder>".repeat(65)), "Слишком сложный")
        rejects(kml("<Folder/>".repeat(2048) + placemark("1,2 3,4")), "Слишком сложный")
        rejects(kml(placemark("1,2 " + " ".repeat(1024 * 1024) + "3,4")), "Слишком длинное")
    }

    @Test fun cancellationDuringParsingDoesNotReturnPartialDraft() {
        val cancel = CancellationException("synthetic cancellation")
        var calls = 0
        val failure = runCatching {
            decodeRouteKml(kml(placemark("1,2 3,4"))) {
                if (++calls == 8) throw cancel
            }
        }.exceptionOrNull()
        assertSame(cancel, failure)
    }

    @Test fun gpxOneSegmentAndKmlHaveSeparateEntryPoints() {
        val gpx = """<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1">
            <trk><name>Образец GPX</name><trkseg><trkpt lat="2" lon="1"/><trkpt lat="4" lon="3"/></trkseg></trk>
            </gpx>""".toByteArray()
        val draft = decodeRouteGpx(gpx)
        assertTrue(draft.fromTrack)
        assertEquals("Образец GPX", draft.title)
        assertEquals(PlaceCoordinates(4.0, 3.0), draft.points.last().coordinates)
        rejects(gpx, "Поддерживается KML 2.2")
    }
}
