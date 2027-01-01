package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates
import java.io.ByteArrayOutputStream
import java.util.concurrent.CancellationException

class M001DocumentsTest {
    @Test fun copyReportsOnlyWrittenBytesAndHonoursCancellation() {
        val bytes = ByteArray(2_100_000)
        MAPSFORGE_MAGIC.toByteArray().copyInto(bytes)
        val out = ByteArrayOutputStream()
        var last = 0L
        assertThrows(CancellationException::class.java) {
            copyMapCandidateWithProgress(bytes.inputStream(), out, bytes.size.toLong(), bytes.size.toLong(), null, {
                assertTrue(it > last)
                assertEquals(out.size().toLong(), it)
                last = it
            }) { if (last > 0) throw CancellationException() }
        }
        assertTrue(last in 1 until bytes.size.toLong())
        assertEquals(last, out.size().toLong())
    }

    @Test fun roundTripAcrossDatelinePreservesNamesAndFullCoordinates() {
        val stops = listOf(RouteStop("1", "Лёд & снег", PlaceCoordinates(64.123456789, 179.999)),
            RouteStop("2", "Берег", PlaceCoordinates(64.5, -179.999)))
        val result = decodeRouteGpx(encodeRouteGpx("Путь <1>", stops, true))
        assertEquals("Путь <1>", result.title)
        assertTrue(result.returnToStart)
        assertEquals(stops.map { it.coordinates }, result.points.map { it.coordinates })
        assertEquals(stops.map { it.title }, result.points.map { it.title })
    }

    @Test fun refusesDtdAndOversizeBeforeParsing() {
        assertThrows(IllegalArgumentException::class.java) {
            decodeRouteGpx("<!DOCTYPE gpx><gpx/>".toByteArray())
        }
        assertThrows(IllegalArgumentException::class.java) { decodeRouteGpx(ByteArray(MAX_ROUTE_DOCUMENT_BYTES + 1)) }
    }

    @Test fun segmentedTrackCopyPreservesTimesAndOmitsUnknownXml() {
        val raw = """<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1" creator="test">
            <trk><name>Берег &amp; лёд</name><trkseg>
            <trkpt lat="65.123456789" lon="179.95"><time>2026-03-01T10:12:34.120+03:00</time></trkpt>
            <trkpt lat="65" lon="-179.95"/></trkseg><trkseg/>
            <trkseg><trkpt lat="66" lon="130"><time>2026-03-03T08:30:00Z</time></trkpt></trkseg>
            </trk><extensions><x xmlns="urn:note">unreviewed</x></extensions></gpx>"""
        val original = previewTrackGpx(raw.toByteArray())
        val copy = encodeReviewedTracks(original)
        assertFalse(copy.decodeToString().contains("unreviewed"))
        assertEquals(original, previewTrackGpx(copy))
        assertEquals(setOf(0, 2), original.tracks.single().pointTimes.keys)
        assertEquals(listOf(2, 0, 1), original.tracks.single().segments.map { it.size })
        assertThrows(Exception::class.java) {
            previewTrackGpx(raw.replace("2026-03-03T08:30:00Z", "bad").toByteArray())
        }
    }
}
