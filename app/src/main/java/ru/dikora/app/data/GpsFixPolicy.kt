package ru.dikora.app.data

/** Host-testable acceptance policy for fresh GPS fixes using monotonic timestamps. */
object GpsFixPolicy {
    const val MAX_ACCEPTED_ACCURACY_METERS = 100f
    const val REQUEST_TIMEOUT_MILLIS = 30_000L
    private const val REQUEST_TIMEOUT_NANOS = REQUEST_TIMEOUT_MILLIS * 1_000_000L
    // Route panel uses one-shot fixes; do not silently present an old fix as current.
    const val ROUTE_FIX_MAX_AGE_NANOS = 60_000_000_000L

    fun isFreshRouteFix(fixElapsedNanos: Long, nowElapsedNanos: Long): Boolean =
        fixElapsedNanos >= 0L && nowElapsedNanos >= fixElapsedNanos &&
            nowElapsedNanos - fixElapsedNanos < ROUTE_FIX_MAX_AGE_NANOS

    fun isAcceptableAccuracy(accuracyMeters: Float?): Boolean =
        accuracyMeters != null && accuracyMeters.isFinite() &&
            accuracyMeters >= 0f && accuracyMeters <= MAX_ACCEPTED_ACCURACY_METERS

    fun isUsableFix(latitude: Double, longitude: Double, accuracyMeters: Float?,
        fixElapsedNanos: Long, startedElapsedNanos: Long, nowElapsedNanos: Long): Boolean =
        CoordinateValidator.isValid(latitude, longitude) &&
            isAcceptableAccuracy(accuracyMeters) &&
            startedElapsedNanos >= 0L && fixElapsedNanos >= startedElapsedNanos && fixElapsedNanos <= nowElapsedNanos &&
            nowElapsedNanos - startedElapsedNanos < REQUEST_TIMEOUT_NANOS
}

