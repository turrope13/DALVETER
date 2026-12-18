package ru.dikora.app.data.connect

import java.time.Duration
import java.time.Instant
import kotlin.math.*

enum class SearchTargetKind { FRESH, LAST_KNOWN, HISTORICAL }
data class SearchTarget(val point: ConnectPoint, val kind: SearchTargetKind)

/** Never select demo data, a different dog or a future-dated point. */
fun selectSearchTarget(dogId: String, sample: TelemetrySnapshot?, historical: ConnectPoint?, now: Instant): SearchTarget? {
    val live = sample?.takeIf { it.fix.dogId == dogId && it.fix.kind == FeedKind.LIVE &&
        it.fix.point.time?.let { time -> !time.isAfter(now) } == true }
    val saved = historical?.takeIf { it.time?.isAfter(now) != true }
    val liveTime = live?.fix?.point?.time
    val savedTime = saved?.time
    if (live != null && (savedTime == null || !savedTime.isAfter(requireNotNull(liveTime)))) {
        val fresh = live.sourceOpen && live.status == FixStatus.FRESH && live.fix.status(now) == FixStatus.FRESH
        return SearchTarget(live.fix.point, if (fresh) SearchTargetKind.FRESH else SearchTargetKind.LAST_KNOWN)
    }
    return saved?.let { SearchTarget(it, SearchTargetKind.HISTORICAL) }
}

fun normalizeHeading(degrees: Double): Double {
    require(degrees.isFinite())
    return ((degrees % 360) + 360) % 360
}

/** Magnetic azimuth plus east-positive declination, compared to a true bearing. */
fun relativeSearchHeading(trueBearing: Double, magneticHeading: Double, declination: Double): Double =
    normalizeHeading(normalizeHeading(trueBearing) - normalizeHeading(magneticHeading + declination) + 180) - 180

/**
 * Milliseconds to the first instant outside the inclusive 2-second reading window.
 * A future, invalid or already expired sensor timestamp is not displayable.
 */
internal fun searchHeadingMillisUntilHidden(sampleElapsedMs: Long, nowElapsedMs: Long): Long? {
    if (sampleElapsedMs < 0 || nowElapsedMs < sampleElapsedMs) return null
    val age = nowElapsedMs - sampleElapsedMs
    return if (age <= 2_000L) 2_001L - age else null
}

fun searchAgeSeconds(point: ConnectPoint, now: Instant): Long? = point.time?.takeUnless { it.isAfter(now) }?.let { Duration.between(it, now).seconds }

enum class SearchOriginState { MISSING, STALE, INACCURATE, READY }
data class SearchGuidance(val state: SearchOriginState, val distanceMeters: Double?, val trueBearing: Double?, val targetAgeSeconds: Long?)

/** Distance is straight-line; bearing is suppressed within the known phone uncertainty.
 * Target accuracy is often unknown, so this is not an arrival or safety guarantee. */
fun searchGuidance(origin: ConnectPoint?, accuracy: Double?, target: SearchTarget, now: Instant): SearchGuidance {
    val age = searchAgeSeconds(target.point, now)
    if (origin == null) return SearchGuidance(SearchOriginState.MISSING, null, null, age)
    val time = origin.time
    if (time == null || time.isAfter(now) || time.isBefore(now.minusSeconds(60))) return SearchGuidance(SearchOriginState.STALE, null, null, age)
    if (accuracy == null || !accuracy.isFinite() || accuracy !in 0.0..100.0) return SearchGuidance(SearchOriginState.INACCURATE, null, null, age)
    val distance = distanceMeters(origin, target.point)
    val bearing = if (distance <= max(accuracy, 5.0) || abs(origin.latitude) >= 89.9 || distance > 20_000_000) null else bearingDegrees(origin, target.point)
    return SearchGuidance(SearchOriginState.READY, distance, bearing, age)
}

/** Local coordinate string: no external map service or network request. */
fun searchCoordinateText(point: ConnectPoint): String = java.lang.String.format(java.util.Locale.ROOT, "%.6f, %.6f", point.latitude, point.longitude)
