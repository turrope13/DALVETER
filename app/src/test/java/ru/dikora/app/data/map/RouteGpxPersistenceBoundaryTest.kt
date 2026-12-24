package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ru.dikora.app.data.PlaceCoordinates
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.CancellationException

/** Synthetic geometry only; no Android picker, location provider or UTC invention. */
class RouteGpxPersistenceBoundaryTest {
    @get:Rule val folder = TemporaryFolder()
    private val tinyRoute = ("<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\">" +
        "<rte><rtept lat=\"1\" lon=\"2\"/><rtept lat=\"3\" lon=\"4\"/></rte></gpx>").encodeToByteArray()

    @Test fun pendingCancellationAfterFinalSaxCallbackDoesNotPublishDraft() {
        val cancellation = CancellationException("synthetic pending cancellation")
        var checks = 0
        // The text-free document has eight start/end SAX events. With the two
        // initial checks this is ten checkpoints before completing the root.
        // Request cancellation after the last callback permitted to complete.
        val failure = runCatching {
            decodeRouteGpx(tinyRoute) { if (++checks > 10) throw cancellation }
        }.exceptionOrNull()
        assertSame(cancellation, failure)
        assertEquals(11, checks)
    }

    @Test fun immediateCancellationKeepsExceptionIdentityAndNormalReadWorks() {
        val cancellation = CancellationException("synthetic cancellation")
        assertSame(cancellation, runCatching {
            decodeRouteGpx(tinyRoute) { throw cancellation }
        }.exceptionOrNull())
        assertEquals(listOf(PlaceCoordinates(1.0,2.0),PlaceCoordinates(3.0,4.0)),
            decodeRouteGpx(tinyRoute).points.map { it.coordinates })
    }

    @Test fun plannedRouteRetainsOrderAcrossDatelineAndPolesWithoutChangingSource() {
        val coordinates = listOf(PlaceCoordinates(89.9,179.75), PlaceCoordinates(89.9,-179.75),
            PlaceCoordinates(90.0,180.0),PlaceCoordinates(90.0,-180.0),PlaceCoordinates(-90.0,0.0))
        val stops = coordinates.mapIndexed { i,p -> RouteStop("synthetic-$i", "Точка $i & <north>",p) }
        val bytes = encodeRouteGpx("Полюса и антимеридиан",stops,true)
        val draft = decodeRouteGpx(bytes)
        assertTrue(draft.returnToStart)
        assertFalse(draft.fromTrack)
        assertEquals(stops.map { it.title },draft.points.map { it.title })
        val expected = coordinates.map { if(it.longitude == 180.0) it.copy(longitude=-180.0) else it }
        assertEquals(expected,draft.points.map { it.coordinates })
        assertEquals(coordinates,stops.map { it.coordinates })
        assertTrue(OfflineGeodesy.leg(coordinates[0],coordinates[1])!!.meters < 1000.0)
        assertEquals(0.0,OfflineGeodesy.leg(coordinates[2],coordinates[3])!!.meters,0.0)
        assertEquals(calculateRouteGeometry(stops,true).completeMeters!!,
            calculateRouteGeometry(draft.points.mapIndexed { i,p -> RouteStop("new-$i",p.title,p.coordinates) },true).completeMeters!!,1e-6)
    }

    @Test fun malformedEmptyOutOfRangeAndDiscontinuousRouteInputFailClosed() {
        val ns = "<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\">"
        val documents = listOf(byteArrayOf(),byteArrayOf(0xC3.toByte(),0x28),
            "$ns</gpx>".encodeToByteArray(),
            "$ns<rte><rtept lat=\"1\" lon=\"2\"/></rte></gpx>".encodeToByteArray(),
            "$ns<rte><rtept lat=\"90.00000000000000001\" lon=\"2\"/><rtept lat=\"3\" lon=\"4\"/></rte></gpx>".encodeToByteArray(),
            "$ns<rte><rtept lat=\"1\"/><rtept lat=\"3\" lon=\"4\"/></rte></gpx>".encodeToByteArray(),
            "$ns<rte><rtept lat=\"1\" lon=\"2\"/><rtept lat=\"3\" lon=\"4\"/></gpx>".encodeToByteArray(),
            "$ns<trk><trkseg><trkpt lat=\"1\" lon=\"2\"/></trkseg><trkseg><trkpt lat=\"3\" lon=\"4\"/></trkseg></trk></gpx>".encodeToByteArray())
        for (document in documents) assertTrue(runCatching { decodeRouteGpx(document) }.isFailure)
    }

    private fun fix(lat: Double,lon: Double,elapsed: Long) = PersonalTrackFix(PlaceCoordinates(lat,lon),elapsed,5f)
    private fun snapshot() = PersonalTrackSnapshot(listOf(
        listOf(fix(89.9,179.75,1_000_000_000),fix(89.9,-179.75,7_000_000_000)),
        listOf(fix(-90.0,180.0,13_000_000_000),fix(-90.0,-180.0,19_000_000_000))),4,0.0,true,false)

    @Test fun dvtKeepsMonotonicTimesAndOrderGpxKeepsOnlyGeometryAndGaps() {
        val store = PersonalTrackStore(folder.newFolder())
        val id = UUID.randomUUID().toString()
        val source = snapshot()
        val stored = store.save(id,source,null)
        val reopened = store.load(id)!!
        assertEquals(source.segments,reopened.snapshot.segments)
        assertEquals(stored.revision,reopened.revision)
        val out = ByteArrayOutputStream()
        exportReviewedPersonalTrackGpx(store,id,reopened.revision){out}
        val bytes = out.toByteArray()
        assertFalse(bytes.decodeToString().contains("<time"))
        val document = previewTrackGpx(bytes)
        val expected = source.segments.map { segment -> segment.map { f ->
            if(f.coordinates.longitude == 180.0) f.coordinates.copy(longitude=-180.0) else f.coordinates } }
        assertEquals(expected,document.tracks.single().segments)
        assertEquals(4,document.pointCount)
        assertTrue(document.estimatedMeters < 1000.0) // no huge gap bridge
        assertEquals(reopened,store.load(id))
    }

    @Test fun duplicateOrReversedMonotonicTimesAcrossSegmentsAreRejected() {
        val source = snapshot()
        for (next in listOf(7_000_000_000L,6_999_999_999L)) {
            val second = source.segments[1].toMutableList().apply { set(0, first().copy(elapsedNanos=next)) }
            val bad = source.copy(segments=listOf(source.segments[0],second))
            assertTrue(runCatching { PersonalTrackCodec.encode(bad) }.isFailure)
            assertTrue(runCatching { encodePersonalTrackGpx(bad) }.isFailure)
        }
    }

    @Test fun cancelledOrStaleReviewedTrackExportNeverOpensDestinationOrChangesSource() {
        val store = PersonalTrackStore(folder.newFolder())
        val id = UUID.randomUUID().toString()
        val saved = store.save(id,snapshot(),null)
        var opens = 0
        val cancellation = CancellationException("synthetic pre-export cancel")
        assertSame(cancellation,runCatching {
            exportReviewedPersonalTrackGpx(store,id,saved.revision,{throw cancellation}) {
                opens++; ByteArrayOutputStream()
            }
        }.exceptionOrNull())
        assertTrue(runCatching {
            exportReviewedPersonalTrackGpx(store,id,"outdated-revision") { opens++; ByteArrayOutputStream() }
        }.isFailure)
        assertEquals(0,opens)
        assertEquals(saved,store.load(id))
    }
}
