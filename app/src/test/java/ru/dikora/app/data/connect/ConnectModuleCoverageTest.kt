package ru.dikora.app.data.connect

import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLException
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the `data/connect` module (previously 0 tests).
 * Pure-JVM logic: geodesy, retry policy, telemetry ingress, Traccar decoding,
 * GPX import, monitor state machine. No Android dependencies.
 */
class ConnectModuleCoverageTest {

    // ---------- ConnectCore: geodesy ----------

    @Test
    fun distanceOnEquatorMatchesGroundTruth() {
        val a = ConnectPoint(0.0, 0.0)
        val b = ConnectPoint(0.0, 0.01)
        // 0.01° of longitude at the equator = 0.01 * pi * R / 180 with R = 6371008.8 m.
        val expected = 0.01 * Math.PI * 6371008.8 / 180.0
        assertEquals(expected, distanceMeters(a, b), 0.5)
    }

    @Test
    fun distanceIsZeroForSamePoint() {
        val p = ConnectPoint(68.0, 178.0)
        assertEquals(0.0, distanceMeters(p, p), 1e-9)
    }

    @Test
    fun bearingPointsNorthAndEast() {
        val origin = ConnectPoint(0.0, 0.0)
        assertEquals(0.0, bearingDegrees(origin, ConnectPoint(1.0, 0.0))!!, 0.5)
        assertEquals(90.0, bearingDegrees(origin, ConnectPoint(0.0, 1.0))!!, 0.5)
        assertEquals(180.0, bearingDegrees(origin, ConnectPoint(-1.0, 0.0))!!, 0.5)
        assertEquals(270.0, bearingDegrees(origin, ConnectPoint(0.0, -1.0))!!, 0.5)
    }

    @Test
    fun bearingIsNullForCoincidentPoints() {
        val p = ConnectPoint(68.0, 178.0)
        assertNull(bearingDegrees(p, p))
    }

    @Test
    fun dogTrackAggregatesSegmentDistances() {
        val track = DogTrack(
            "t",
            listOf(
                listOf(ConnectPoint(0.0, 0.0), ConnectPoint(0.0, 0.01)),
                listOf(ConnectPoint(0.0, 0.02), ConnectPoint(0.0, 0.03)),
            ),
        )
        assertEquals(4, track.pointCount)
        val expected = 2 * (0.01 * Math.PI * 6371008.8 / 180.0)
        assertEquals(expected, track.distanceMeters, 1.0)
        assertEquals(ConnectPoint(0.0, 0.03), track.lastPoint)
    }

    // ---------- ConnectCore: fix status ----------

    private val now: Instant = Instant.parse("2026-12-22T12:00:00Z")

    @Test
    fun statusIsHistoricalForImportedAndDemoForDemo() {
        val imported = DogFix("d1", ConnectPoint(1.0, 1.0, now), FeedKind.IMPORTED)
        assertEquals(FixStatus.HISTORICAL, imported.status(now))
        val demo = DogFix("d1", ConnectPoint(1.0, 1.0, now), FeedKind.DEMO)
        assertEquals(FixStatus.DEMO, demo.status(now))
    }

    @Test
    fun statusIsFreshInsideWindowAndStaleOutside() {
        val fresh = DogFix("d1", ConnectPoint(1.0, 1.0, now.minusSeconds(10)), FeedKind.LIVE)
        assertEquals(FixStatus.FRESH, fresh.status(now))
        val stale = DogFix("d1", ConnectPoint(1.0, 1.0, now.minusSeconds(31)), FeedKind.LIVE)
        assertEquals(FixStatus.STALE, stale.status(now))
    }

    @Test
    fun statusIsUnknownWithoutTimeOrWithFutureTime() {
        val noTime = DogFix("d1", ConnectPoint(1.0, 1.0, null), FeedKind.LIVE)
        assertEquals(FixStatus.UNKNOWN, noTime.status(now))
        val future = DogFix("d1", ConnectPoint(1.0, 1.0, now.plusSeconds(5)), FeedKind.LIVE)
        assertEquals(FixStatus.UNKNOWN, future.status(now))
    }

    @Test(expected = IllegalArgumentException::class)
    fun statusRejectsOutOfRangeWindow() {
        DogFix("d1", ConnectPoint(1.0, 1.0, now), FeedKind.LIVE).status(now, staleSeconds = 0)
    }

    // ---------- input validation ----------

    @Test(expected = IllegalArgumentException::class)
    fun dogProfileRejectsIllegalId() {
        DogProfile("bad id!", "Beta", DeviceFamily.GARMIN, "Alpha")
    }

    @Test(expected = IllegalArgumentException::class)
    fun dogProfileRejectsBlankName() {
        DogProfile("d1", "   ", DeviceFamily.GARMIN, "Alpha")
    }

    @Test(expected = IllegalArgumentException::class)
    fun connectPointRejectsLatitudeAbove90() {
        ConnectPoint(91.0, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dogFixRejectsBatteryAbove100() {
        DogFix("d1", ConnectPoint(1.0, 1.0), FeedKind.LIVE, batteryPercent = 101)
    }

    // ---------- ConnectRetry ----------

    @Test
    fun retrySuccessResetsToCadence() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        retry.fail(ConnectHttpFailure(503), now)
        val decision = retry.success()
        assertEquals(0, decision.consecutiveFailures)
        assertEquals(10L, decision.delaySeconds)
        assertFalse(decision.stopped)
    }

    @Test
    fun retryClassifiesHttpStatuses() {
        fun fresh() = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        // Each classification gets a fresh owner: AUTH stops the retry chain.
        assertEquals(ConnectFailure.RATE_LIMIT, fresh().fail(ConnectHttpFailure(429), now).failure)
        assertEquals(ConnectFailure.AUTH, fresh().fail(ConnectHttpFailure(401), now).failure)
        assertEquals(ConnectFailure.SERVER, fresh().fail(ConnectHttpFailure(503), now).failure)
        assertEquals(ConnectFailure.TLS, fresh().fail(SSLException("x"), now).failure)
        assertEquals(ConnectFailure.NETWORK, fresh().fail(java.io.IOException("x"), now).failure)
        assertEquals(ConnectFailure.FORMAT, fresh().fail(ConnectFormatFailure(), now).failure)
    }

    @Test
    fun retryStopsOnAuthFailure() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        val decision = retry.fail(ConnectHttpFailure(403), now)
        assertTrue(decision.stopped)
        assertNull(decision.delaySeconds)
        // A stopped owner stays stopped even on further failures.
        val again = retry.fail(ConnectHttpFailure(503), now)
        assertTrue(again.stopped)
    }

    @Test
    fun retryBackoffGrowsAndCapsAt60s() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        val delays = (1..4).map { retry.fail(java.io.IOException("x"), now).delaySeconds!! }
        // base = cadence.seconds shl min(count,3), capped at 60: 20,40,60,60
        assertEquals(listOf(20L, 40L, 60L, 60L), delays)
        assertEquals(4, retry.decision.consecutiveFailures)
    }

    @Test
    fun retryHonoursNumericRetryAfterWhenLarger() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        val decision = retry.fail(ConnectHttpFailure(429, retryAfter = "45"), now)
        assertTrue(decision.delaySeconds!! >= 45L)
    }

    @Test
    fun retryStopsWhenServerAsksForVeryLongWait() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        val farFuture = now.plusSeconds(400).atZone(ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME)
        val decision = retry.fail(ConnectHttpFailure(503, retryAfter = farFuture), now)
        assertEquals(ConnectFailure.LONG_WAIT, decision.failure)
        assertTrue(decision.stopped)
    }

    @Test
    fun retryAfterSecondsParsesDigitsAndRfc1123() {
        assertEquals(90L, retryAfterSeconds("90", now))
        assertNull(retryAfterSeconds(null, now))
        assertNull(retryAfterSeconds("soon", now))
        assertNull(retryAfterSeconds("", now))
        // RFC-1123 strings carry an offset; Instant cannot format them directly.
        val raw = now.plusSeconds(60).atZone(ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME)
        assertEquals(60L, retryAfterSeconds(raw, now))
        val past = now.minusSeconds(60).atZone(ZoneOffset.UTC).format(DateTimeFormatter.RFC_1123_DATE_TIME)
        assertEquals(0L, retryAfterSeconds(past, now))
    }

    // ---------- ConnectTelemetry ingress ----------

    private fun liveFix(id: String, time: Instant) =
        DogFix(id, ConnectPoint(68.0, 178.0, time), FeedKind.LIVE, batteryPercent = 80)

    @Test
    fun telemetryOpenIngestSnapshotHappyPath() {
        val telemetry = ConnectTelemetry()
        val token = telemetry.open("traccar", FeedKind.LIVE, setOf("dog1"))
        val fix = liveFix("dog1", now.minusSeconds(5))
        assertTrue(telemetry.ingest("traccar", token, fix, now))
        val snapshot = telemetry.snapshot("dog1", now)!!
        assertEquals(FixStatus.FRESH, snapshot.status)
        assertTrue(snapshot.sourceOpen)
        assertEquals(80, snapshot.fix.batteryPercent)
    }

    @Test
    fun telemetryRejectsStaleFutureAndDuplicateWatermarks() {
        val telemetry = ConnectTelemetry()
        val token = telemetry.open("traccar", FeedKind.LIVE, setOf("dog1"))
        assertFalse(telemetry.ingest("traccar", token, liveFix("dog1", now.minusSeconds(60)), now))
        assertFalse(telemetry.ingest("traccar", token, liveFix("dog1", now.plusSeconds(1)), now))
        val t = now.minusSeconds(5)
        assertTrue(telemetry.ingest("traccar", token, liveFix("dog1", t), now))
        // Same timestamp is not "after" the watermark — rejected.
        assertFalse(telemetry.ingest("traccar", token, liveFix("dog1", t), now))
        assertTrue(telemetry.ingest("traccar", token, liveFix("dog1", t.plusSeconds(1)), now))
    }

    @Test
    fun telemetryRejectsForeignTokensAndDogs() {
        val telemetry = ConnectTelemetry()
        val token = telemetry.open("traccar", FeedKind.LIVE, setOf("dog1"))
        assertFalse(telemetry.ingest("traccar", "wrong-token", liveFix("dog1", now), now))
        assertFalse(telemetry.ingest("traccar", token, liveFix("other-dog", now), now))
        // Correct token + bound dog is accepted (control case).
        assertTrue(telemetry.ingest("traccar", token, liveFix("dog1", now), now))
    }

    @Test
    fun telemetryClosedSessionTurnsFreshIntoStale() {
        val telemetry = ConnectTelemetry()
        val token = telemetry.open("traccar", FeedKind.LIVE, setOf("dog1"))
        assertTrue(telemetry.ingest("traccar", token, liveFix("dog1", now.minusSeconds(5)), now))
        assertTrue(telemetry.close("traccar", token))
        val snapshot = telemetry.snapshot("dog1", now)!!
        assertEquals(FixStatus.STALE, snapshot.status)
        assertFalse(snapshot.sourceOpen)
    }

    @Test(expected = IllegalArgumentException::class)
    fun telemetryRejectsImportedKind() {
        ConnectTelemetry().open("file", FeedKind.IMPORTED, setOf("dog1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun telemetryRejectsDoubleAssignmentOfSameDog() {
        val telemetry = ConnectTelemetry()
        telemetry.open("src1", FeedKind.LIVE, setOf("dog1"))
        telemetry.open("src2", FeedKind.LIVE, setOf("dog1"))
    }

    @Test
    fun telemetryForgetClearsHistory() {
        val telemetry = ConnectTelemetry()
        val token = telemetry.open("traccar", FeedKind.LIVE, setOf("dog1"))
        telemetry.ingest("traccar", token, liveFix("dog1", now.minusSeconds(5)), now)
        assertTrue(telemetry.history("dog1").isNotEmpty())
        assertTrue(telemetry.close("traccar", token))
        telemetry.forget("dog1")
        assertNull(telemetry.snapshot("dog1", now))
        assertTrue(telemetry.history("dog1").isEmpty())
    }

    // ---------- TraccarDecoder ----------

    private fun decoder() = TraccarDecoder(mapOf(7L to "dog1"))

    private fun validRow(): Map<String, Any?> = mapOf(
        "deviceId" to 7,
        "valid" to true,
        "latitude" to 68.0,
        "longitude" to 178.0,
        "fixTime" to "2026-12-22T11:59:50Z",
        "attributes" to mapOf("batteryLevel" to 77.0),
        "accuracy" to 4.5,
    )

    @Test
    fun decoderAcceptsValidRow() {
        val fix = decoder().decode(validRow())!!
        assertEquals("dog1", fix.fix.dogId)
        assertEquals(FeedKind.LIVE, fix.fix.kind)
        assertEquals(77, fix.fix.batteryPercent)
        assertEquals(4.5, fix.accuracyMeters!!, 0.0)
    }

    @Test
    fun decoderRejectsUnknownInvalidAndOutdatedRows() {
        val d = decoder()
        assertNull(d.decode(validRow() + ("deviceId" to 99)))
        assertNull(d.decode(validRow() + ("valid" to false)))
        assertNull(d.decode(validRow() + ("outdated" to true)))
        assertNull(d.decode(validRow() + ("latitude" to "68.0")))
        assertNull(d.decode(validRow() + ("fixTime" to "not-a-time")))
        assertNull(d.decode(mapOf("deviceId" to 7, "valid" to true, "latitude" to 68.0, "longitude" to 178.0)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun decoderRejectsEmptyBindings() {
        TraccarDecoder(emptyMap())
    }

    @Test(expected = IllegalArgumentException::class)
    fun decoderRejectsDuplicateDogIds() {
        TraccarDecoder(mapOf(1L to "same", 2L to "same"))
    }

    // ---------- ConnectMonitor / ConnectGroup state machine ----------

    private fun traccarRow(dog: String, time: Instant, accuracy: Double? = 5.0) =
        TraccarFix(liveFix(dog, time), accuracy)

    @Test
    fun monitorEmitsFixLostWhenFreshnessExpires() {
        val monitor = ConnectMonitor("dog1")
        val first = monitor.received(listOf(traccarRow("dog1", now.minusSeconds(5))), now)
        assertEquals(FixStatus.FRESH, first.snapshot!!.status)
        assertTrue(first.events.isEmpty())
        val lost = monitor.tick(now.plusSeconds(60))
        assertEquals(listOf(ConnectMonitor.Event.FIX_LOST), lost.events)
    }

    @Test
    fun monitorEmitsFixRestoredAfterFailureGap() {
        val monitor = ConnectMonitor("dog1")
        monitor.received(listOf(traccarRow("dog1", now.minusSeconds(5))), now)
        monitor.failed(now)
        val restored = monitor.received(listOf(traccarRow("dog1", now.minusSeconds(1))), now)
        assertTrue(restored.events.contains(ConnectMonitor.Event.FIX_RESTORED))
    }

    @Test
    fun monitorIgnoresStaleAndForeignRows() {
        val monitor = ConnectMonitor("dog1")
        val staleRow = traccarRow("dog1", now.minusSeconds(120))
        val foreignRow = traccarRow("other", now.minusSeconds(5))
        val importedRow = TraccarFix(liveFix("dog1", now.minusSeconds(5)).copy(kind = FeedKind.IMPORTED), 5.0)
        val result = monitor.received(listOf(staleRow, foreignRow, importedRow), now)
        assertNull(result.snapshot)
        assertTrue(result.events.isEmpty())
    }

    @Test
    fun monitorFailureCountIsCappedAndDelayGrows() {
        val monitor = ConnectMonitor("dog1")
        assertEquals(10L, monitor.nextDelaySeconds())
        repeat(5) { monitor.failed(now) }
        assertEquals(3, monitor.failures)
        // 10 << min(failures,3), capped to 60
        assertEquals(60L, monitor.nextDelaySeconds())
    }

    @Test
    fun stoppedMonitorIgnoresRows() {
        val monitor = ConnectMonitor("dog1")
        monitor.stop()
        val result = monitor.received(listOf(traccarRow("dog1", now.minusSeconds(5))), now)
        assertNull(result.snapshot)
        assertTrue(result.events.isEmpty())
    }

    @Test
    fun groupMonitorFansOutToAllDogs() {
        val group = ConnectGroup(mapOf(1L to "dog1", 2L to "dog2"))
        val groupMonitor = ConnectGroupMonitor(group)
        val result = groupMonitor.received(
            listOf(
                traccarRow("dog1", now.minusSeconds(5)),
                traccarRow("dog2", now.minusSeconds(4)),
            ),
            now,
        )
        assertEquals(setOf("dog1", "dog2"), result.snapshots.keys)
        assertEquals(2, result.freshCount)
        assertEquals(setOf("dog1", "dog2"), group.dogs.toSet())
        // nextDelaySeconds across dogs is at least the base cadence.
        assertTrue(groupMonitor.nextDelaySeconds() >= 10L)
        groupMonitor.stop()
    }

    @Test(expected = IllegalArgumentException::class)
    fun groupRejectsZoneForUnboundDog() {
        ConnectGroup(mapOf(1L to "dog1"), mapOf("ghost" to ConnectZone("z", ConnectPoint(68.0, 178.0), 100.0)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun groupRejectsEmptyBindings() {
        ConnectGroup(emptyMap())
    }

    // ---------- GPX import ----------

    private val gpx = """
        <?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
          <trk>
            <name>Beta</name>
            <trkseg>
              <trkpt lat="68.0" lon="178.0"><time>2026-01-01T00:00:00Z</time></trkpt>
              <trkpt lat="68.001" lon="178.0"/>
            </trkseg>
          </trk>
        </gpx>
    """.trimIndent().toByteArray()

    @Test
    fun gpxParsesTrackWithTimestamp() {
        val tracks = parseDogGpx(gpx)
        assertEquals(1, tracks.size)
        val track = tracks.single()
        assertEquals("Beta", track.name)
        assertEquals(2, track.pointCount)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), track.segments.first().first().time)
        assertNull(track.segments.first().last().time)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gpxRejectsDoctype() {
        val evil = """<?xml version="1.0"?><!DOCTYPE gpx [<!ENTITY x "y">]><gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"/>""".toByteArray()
        parseDogGpx(evil)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gpxRejectsDocumentWithoutTracks() {
        val empty = """<?xml version="1.0"?><gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"/>""".toByteArray()
        parseDogGpx(empty)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gpxRejectsDuplicateTrackName() {
        val dup = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>A</name><name>B</name>
                <trkseg><trkpt lat="68.0" lon="178.0"/></trkseg>
              </trk>
            </gpx>
        """.trimIndent().toByteArray()
        parseDogGpx(dup)
    }

    @Test(expected = IllegalArgumentException::class)
    fun gpxRejectsEmptyByteArray() {
        parseDogGpx(ByteArray(0))
    }

    // ---------- GarminPagePair ----------

    @Test(expected = IllegalArgumentException::class)
    fun garminPairRejectsIllegalTransmitter() {
        GarminPagePair(0)
    }

    @Test
    fun garminPairRequiresBothPagesInsideWindow() {
        val pair = GarminPagePair(1)
        val page1 = listOf(1, 0, 0, 0, 0, 0, 0, 0)
        val page2 = listOf(2, 0, 0, 0, 0, 0, 0, 0)
        assertNull(pair.receive(page1, 100, now))
        // Second page arriving too late (>1000 ms after first) is dropped.
        assertNull(pair.receive(page2, 2000, now))
        assertNull(pair.receive(page1, 100, now))
        // Going back in time is rejected.
        assertNull(pair.receive(page2, 50, now))
        // Wrong page size is rejected.
        assertNull(pair.receive(listOf(1, 2, 3), 150, now))
        pair.reset()
    }

    @Test
    fun retryDecisionSafeTextNeverLeaksInternals() {
        val retry = ConnectRetry(ConnectCadence.STANDARD) { 0L }
        val stopped = retry.fail(ConnectHttpFailure(401), now)
        val text = stopped.safeText()
        assertTrue(text.contains("Автоопрос остановлен"))
        assertFalse(text.contains("401"))
        val ok = retry.decision
        assertNotNull(ok.safeText())
    }
}
