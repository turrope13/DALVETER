package dalveter.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for telemetry and geo layers (previously untested):
 * collector bounds/states, tracking review metrics, motion comparison,
 * relative range, route projection, geo assessment and waypoint distances.
 */
class IntelligenceTelemetryGeoTest {

    private val now = 1_000_000L

    // ---------- Geo invariants & math ----------

    @Test(expected = IllegalArgumentException::class)
    fun geoPointRejectsLatitudeAbove90() {
        GeoPoint(91.0, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun geoFixRejectsHugeAccuracy() {
        GeoFix(GeoPoint(0.0, 0.0), accuracyMeters = 100_001.0)
    }

    @Test
    fun geoMathMatchesEquatorGroundTruth() {
        val d = GeoMath.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01))
        val expected = Math.toRadians(0.01) * 6_371_008.8
        assertEquals(expected, d, 0.5)
        assertEquals(0.0, GeoMath.distanceMeters(GeoPoint(10.0, 20.0), GeoPoint(10.0, 20.0)), 1e-6)
    }

    // ---------- GeoRoute ----------

    private val route = GeoRoute(
        id = "r1",
        revision = 3,
        points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.1), GeoPoint(0.0, 0.2)),
    )

    @Test(expected = IllegalArgumentException::class)
    fun routeRejectsSinglePoint() {
        GeoRoute("r", 0, listOf(GeoPoint(0.0, 0.0)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun routeRejectsSubCentimetreDuplicates() {
        GeoRoute("r", 0, listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.0)))
    }

    @Test
    fun routeLengthSumsSegmentsAndPointsAreUnmodifiable() {
        // 0.2° of longitude at the equator ≈ 22 239 m
        val expected = Math.toRadians(0.2) * 6_371_008.8
        assertEquals(expected, route.lengthMeters, 5.0)
        val thrown = runCatching { (route.points as MutableList).add(GeoPoint(1.0, 1.0)) }.exceptionOrNull()
        assertTrue(thrown is UnsupportedOperationException)
    }

    @Test
    fun projectOnRoutePointIsNearZeroDistance() {
        val p = route.project(GeoPoint(0.0, 0.05))
        assertTrue("distance=${p.distanceMeters}", p.distanceMeters < 1.0)
        assertEquals(0, p.segmentIndex) // 0.05° sits on segment [0.0, 0.1]
        assertTrue("along=${p.alongMeters}", p.alongMeters > 4_000.0 && p.alongMeters < 7_000.0)
        assertFalse(p.ambiguous)
    }

    @Test
    fun projectOffRouteReportsDeviationDistance() {
        val p = route.project(GeoPoint(0.01, 0.05)) // ~1.1 km north of the route
        assertTrue("distance=${p.distanceMeters}", p.distanceMeters > 1_000.0)
        assertTrue(p.distanceMeters < 1_250.0)
    }

    // ---------- GeoAdvisor ----------

    private fun freshFix(lat: Double, lon: Double, accuracy: Double = 5.0, at: Long = now - 10) =
        Observation(GeoFix(GeoPoint(lat, lon), accuracy), "gps", at)

    @Test
    fun geoAssessHandlesMissingRouteAndFix() {
        assertEquals(GeoState.NO_ROUTE, GeoAdvisor.assess(null, null, now).state)
        assertEquals(GeoState.NO_FIX, GeoAdvisor.assess(route, null, now).state)
    }

    @Test
    fun geoAssessClassifiesClockAndAccuracyStates() {
        val noTime = Observation(GeoFix(GeoPoint(0.0, 0.05), 5.0), "gps", null)
        assertEquals(GeoState.UNKNOWN_TIME, GeoAdvisor.assess(route, noTime, now).state)
        val stale = freshFix(0.0, 0.05, at = now - 600)
        assertEquals(GeoState.STALE, GeoAdvisor.assess(route, stale, now).state)
        val future = freshFix(0.0, 0.05, at = now + 60)
        assertEquals(GeoState.FUTURE, GeoAdvisor.assess(route, future, now).state)
        val noAccuracy = freshFix(0.0, 0.05).let { Observation(GeoFix(it.value.point, null), "gps", now - 10) }
        assertEquals(GeoState.UNKNOWN_ACCURACY, GeoAdvisor.assess(route, noAccuracy, now).state)
        val lowAccuracy = freshFix(0.0, 0.05, accuracy = 80.0)
        assertEquals(GeoState.LOW_ACCURACY, GeoAdvisor.assess(route, lowAccuracy, now).state)
    }

    @Test
    fun geoAssessPlacesFixOnOrOffThePlannedLine() {
        val onLine = freshFix(0.0, 0.05, accuracy = 5.0)
        assertEquals(GeoState.NEAR_PLANNED_LINE, GeoAdvisor.assess(route, onLine, now).state)

        val offLine = freshFix(0.02, 0.05, accuracy = 5.0) // ~2.2 km north
        assertEquals(GeoState.POSSIBLE_DEVIATION, GeoAdvisor.assess(route, offLine, now).state)
    }

    @Test
    fun geoNoticeMapsStatesToPriorities() {
        val deviation = GeoAdvisor.notice(GeoAdvisor.assess(route, freshFix(0.02, 0.05), now))
        assertEquals(ReviewPriority.CHECK_NOW, deviation.priority)
        val near = GeoAdvisor.notice(GeoAdvisor.assess(route, freshFix(0.0, 0.05), now))
        assertEquals(ReviewPriority.INFORMATION, near.priority)
        val noRoute = GeoAdvisor.notice(GeoAdvisor.assess(null, null, now))
        assertEquals(ReviewPriority.VERIFY, noRoute.priority)
        assertEquals("geo:route", noRoute.key)
    }

    // ---------- WaypointAdvisor ----------

    @Test
    fun waypointDistancesSortByProximity() {
        val near = GeoWaypoint("near", GeoPoint(0.0, 0.001))
        val far = GeoWaypoint("far", GeoPoint(0.0, 0.05))
        val distances = WaypointAdvisor.distances(freshFix(0.0, 0.0), listOf(far, near), now)!!
        assertEquals(listOf("near", "far"), distances.map { it.id })
        assertTrue(distances[0].meters < distances[1].meters)
    }

    @Test
    fun waypointDistancesNullWithoutFreshAccurateFix() {
        val points = listOf(GeoWaypoint("w", GeoPoint(0.0, 0.01)))
        assertNull(WaypointAdvisor.distances(null, points, now))
        val stale = freshFix(0.0, 0.0, at = now - 600)
        assertNull(WaypointAdvisor.distances(stale, points, now))
        val sloppy = freshFix(0.0, 0.0, accuracy = 80.0)
        assertNull(WaypointAdvisor.distances(sloppy, points, now))
    }

    @Test(expected = IllegalArgumentException::class)
    fun waypointDistancesRejectDuplicateIds() {
        WaypointAdvisor.distances(
            freshFix(0.0, 0.0),
            listOf(GeoWaypoint("d", GeoPoint(0.0, 0.01)), GeoWaypoint("d", GeoPoint(0.0, 0.02))),
            now,
        )
    }

    // ---------- TelemetryCollector ----------

    private fun telemetry(id: String, battery: Int = 80, at: Long = now - 5) =
        DeviceTelemetry(id, battery = Observation(battery, "src", at))

    @Test
    fun collectorSortsFeedsAndReportsStates() {
        val okB = TelemetryFeed("b") { listOf(telemetry("d2")) }
        val okA = TelemetryFeed("a") { listOf(telemetry("d1")) }
        val empty = TelemetryFeed("c") { emptyList() }
        val failing = TelemetryFeed("d") { throw IllegalStateException("boom") }
        val batch = TelemetryCollector.collect(listOf(failing, empty, okB, okA))
        assertEquals(listOf("a", "b", "c", "d"), batch.feeds.map { it.id })
        assertEquals(
            listOf(FeedState.RECEIVED, FeedState.RECEIVED, FeedState.EMPTY, FeedState.FAILED),
            batch.feeds.map { it.state },
        )
        assertEquals(listOf("d1", "d2"), batch.readings.map { it.deviceId })
        // Failure reports never leak the exception message.
        assertTrue(batch.feeds.none { it.id.contains("boom") })
    }

    @Test
    fun collectorEnforcesGlobalReadingLimit() {
        val big = TelemetryFeed("a") { (1..2000).map { telemetry("d$it") } }
        val overflow = TelemetryFeed("b") { listOf(telemetry("overflow")) }
        val batch = TelemetryCollector.collect(listOf(big, overflow))
        assertEquals(2_000, batch.readings.size)
        assertEquals(FeedState.RECEIVED, batch.feeds.first { it.id == "a" }.state)
        assertEquals(FeedState.LIMIT_EXCEEDED, batch.feeds.first { it.id == "b" }.state)
    }

    @Test(expected = InterruptedException::class)
    fun collectorPropagatesInterruption() {
        try {
            TelemetryCollector.collect(listOf(TelemetryFeed("x") { throw InterruptedException("stop") }))
        } finally {
            Thread.interrupted() // clear the interrupt flag so later tests are unaffected
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun collectorRejectsDuplicateFeedIds() {
        TelemetryCollector.collect(listOf(TelemetryFeed("x") { emptyList() }, TelemetryFeed("x") { emptyList() }))
    }

    // ---------- TrackingAdvisor ----------

    private val roster = DeviceRoster(listOf(TrackedDevice("dev1", DeviceKind.COLLAR)))

    @Test
    fun trackingFlagsMissingPositionAndLowBattery() {
        val readings = listOf(
            DeviceTelemetry(
                "dev1",
                position = freshFix(68.0, 178.0),
                battery = Observation(15, "src", now - 5),
            ),
        )
        val review = TrackingAdvisor.review(roster, readings, now)
        val status = review.devices.single()
        assertEquals(MetricState.FRESH, status.position.state)
        assertEquals(MetricState.FRESH, status.battery.state)
        val batteryNotice = review.notices.first { it.key == "tracking:dev1:battery" }
        assertEquals(ReviewPriority.VERIFY, batteryNotice.priority)
        assertTrue(batteryNotice.message.contains("порог"))
        val positionNotice = review.notices.first { it.key == "tracking:dev1:position" }
        assertEquals(ReviewPriority.INFORMATION, positionNotice.priority)
        assertEquals(0, review.ignoredUnknownCount)
    }

    @Test
    fun trackingReportsMissingAndUnknownReadings() {
        val empty = TrackingAdvisor.review(roster, emptyList(), now)
        assertEquals(MetricState.MISSING, empty.devices.single().position.state)
        assertEquals(MetricState.MISSING, empty.devices.single().battery.state)

        val foreign = TrackingAdvisor.review(roster, listOf(telemetry("ghost-device")), now)
        assertEquals(1, foreign.ignoredUnknownCount)
        assertEquals(MetricState.MISSING, foreign.devices.single().position.state)
    }

    @Test
    fun trackingDegradesFreshPositionOnAccuracy() {
        val sloppy = freshFix(68.0, 178.0, accuracy = 80.0) // policy default max 100 → still fresh
        val ok = TrackingAdvisor.review(roster, listOf(DeviceTelemetry("dev1", position = sloppy)), now)
        assertEquals(MetricState.FRESH, ok.devices.single().position.state)

        val worse = freshFix(68.0, 178.0, accuracy = 150.0)
        val low = TrackingAdvisor.review(roster, listOf(DeviceTelemetry("dev1", position = worse)), now)
        assertEquals(MetricState.LOW_ACCURACY, low.devices.single().position.state)
    }

    @Test
    fun trackingConflictWhenTwoFreshSourcesDisagree() {
        val readings = listOf(
            DeviceTelemetry("dev1", position = Observation(GeoFix(GeoPoint(68.0, 178.0), 5.0), "srcA", now - 5)),
            DeviceTelemetry("dev1", position = Observation(GeoFix(GeoPoint(68.1, 178.1), 5.0), "srcB", now - 5)),
        )
        val review = TrackingAdvisor.review(roster, readings, now)
        assertEquals(MetricState.CONFLICT, review.devices.single().position.state)
    }

    // ---------- MotionAdvisor ----------

    private fun pos(lat: Double, lon: Double, source: String = "gps", at: Long = now - 60, accuracy: Double? = 5.0) =
        Observation(GeoFix(GeoPoint(lat, lon), accuracy), source, at)

    @Test
    fun motionRejectsMismatchedDevicesAndMissingPositions() {
        val a = DeviceTelemetry("d1", position = pos(0.0, 0.0))
        val b = DeviceTelemetry("d2", position = pos(0.0, 0.001))
        assertEquals(MotionState.DIFFERENT_DEVICE, MotionAdvisor.compare(a, b, now).state)
        val noPosition = a.copy(position = null, battery = Observation(80, "src", now - 5))
        assertEquals(MotionState.INSUFFICIENT, MotionAdvisor.compare(a, noPosition, now).state)
    }

    @Test
    fun motionRejectsTimeAndSourceAnomalies() {
        val base = DeviceTelemetry("d1", position = pos(0.0, 0.0, at = now - 120))
        val otherSource = DeviceTelemetry("d1", position = pos(0.0, 0.001, source = "manual", at = now - 60))
        assertEquals(MotionState.DIFFERENT_SOURCE, MotionAdvisor.compare(base, otherSource, now).state)

        val sameTime = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now - 120))
        assertEquals(MotionState.INVALID_TIME, MotionAdvisor.compare(base, sameTime, now).state)

        val future = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now + 30))
        assertEquals(MotionState.INVALID_TIME, MotionAdvisor.compare(base, future, now).state)

        val tooFarApart = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now - 60))
        assertEquals(MotionState.INVALID_TIME, MotionAdvisor.compare(base, tooFarApart, now, maxIntervalSeconds = 30).state)
    }

    @Test
    fun motionDetectsStaleAndLowAccuracy() {
        // STALE is evaluated on the later fix (b); both fixes are outside the freshness window.
        val older = DeviceTelemetry("d1", position = pos(0.0, 0.0, at = now - 700))
        val old = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now - 600))
        assertEquals(MotionState.STALE, MotionAdvisor.compare(older, old, now).state)
        val recent = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now - 60))

        val sloppy = DeviceTelemetry("d1", position = pos(0.0, 0.0, accuracy = 150.0, at = now - 120))
        assertEquals(MotionState.LOW_ACCURACY, MotionAdvisor.compare(sloppy, recent, now).state)

        val unknownAccuracy = DeviceTelemetry("d1", position = pos(0.0, 0.0, accuracy = null, at = now - 120))
        assertEquals(MotionState.LOW_ACCURACY, MotionAdvisor.compare(unknownAccuracy, recent, now).state)
    }

    @Test
    fun motionSeparatesUncertaintyFromRealDisplacement() {
        val origin = DeviceTelemetry("d1", position = pos(0.0, 0.0, at = now - 120))
        // Same point twice → movement within combined accuracy is UNCERTAIN.
        val samePlace = DeviceTelemetry("d1", position = pos(0.0, 0.0, at = now - 60))
        assertEquals(MotionState.UNCERTAIN, MotionAdvisor.compare(origin, samePlace, now).state)

        // ~111 m apart with ±5 m accuracy → measurable displacement.
        val moved = DeviceTelemetry("d1", position = pos(0.0, 0.001, at = now - 60))
        val estimate = MotionAdvisor.compare(origin, moved, now)
        assertEquals(MotionState.DISPLACEMENT, estimate.state)
        assertTrue(estimate.straightLineMeters!! > 100.0)
        assertTrue(estimate.averageDisplacementMps!! > 1.0)
    }

    // ---------- RelativeRange ----------

    @Test
    fun relativeRangeNeedsTwoFreshAccurateCloseInTimeFixes() {
        val a = Metric(MetricState.FRESH, freshFix(0.0, 0.0, at = now - 10))
        val b = Metric(MetricState.FRESH, freshFix(0.0, 0.01, at = now - 20))
        val meters = RelativeRange.meters(a, b, now)!!
        val expected = Math.toRadians(0.01) * 6_371_008.8
        assertEquals(expected, meters, 1.0)

        val skewed = Metric(MetricState.FRESH, freshFix(0.0, 0.01, at = now - 100))
        assertNull(RelativeRange.meters(a, skewed, now)) // skew 90s > default 30s

        val sloppy = Metric(MetricState.FRESH, freshFix(0.0, 0.01, accuracy = 150.0, at = now - 15))
        assertNull(RelativeRange.meters(a, sloppy, now))

        val notFresh = Metric(MetricState.STALE, freshFix(0.0, 0.01, at = now - 600))
        assertNull(RelativeRange.meters(a, notFresh, now))
    }

    // ---------- policies & rosters ----------

    @Test(expected = IllegalArgumentException::class)
    fun trackingPolicyRejectsNegativeAge() {
        TrackingPolicy(positionMaxAge = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun geoPolicyRejectsZeroCorridor() {
        GeoPolicy(corridorMeters = 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rosterRejectsDuplicateDevices() {
        DeviceRoster(listOf(TrackedDevice("x", DeviceKind.PHONE), TrackedDevice("x", DeviceKind.PHONE)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun trackedDeviceRejectsUnsafeIds() {
        TrackedDevice("../escape", DeviceKind.PHONE)
    }

    @Test(expected = IllegalArgumentException::class)
    fun deviceTelemetryRequiresAtLeastOneObservation() {
        DeviceTelemetry("d1")
    }
}
