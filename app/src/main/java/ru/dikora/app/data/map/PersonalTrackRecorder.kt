package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates

/** A user-started, single-owner recording session. No location access or disk writes here. */
data class PersonalTrackFix(val coordinates: PlaceCoordinates, val elapsedNanos: Long, val accuracyMeters: Float)

/** Reject unusable observations before creating a local track or continuation copy. */
internal fun PersonalTrackFix.isUsableAt(nowNanos: Long, notBeforeNanos: Long = 0L): Boolean =
    hasFreshTimestamp(nowNanos, notBeforeNanos) && hasUsablePosition()

private fun PersonalTrackFix.hasFreshTimestamp(nowNanos: Long, notBeforeNanos: Long): Boolean =
    notBeforeNanos >= 0L && elapsedNanos in notBeforeNanos..nowNanos &&
        nowNanos - elapsedNanos <= TRACK_MAX_AGE_NANOS

private fun PersonalTrackFix.hasUsablePosition(): Boolean =
    CoordinateValidator.isValid(coordinates.latitude, coordinates.longitude) &&
        accuracyMeters.isFinite() && accuracyMeters in 0f..TRACK_MAX_ACCURACY_METERS

private const val TRACK_MAX_AGE_NANOS = 10_000_000_000L
private const val TRACK_MAX_ACCURACY_METERS = 50f
private const val MIN_MOVEMENT_METERS = 5.0

enum class PersonalTrackDecision { RECORDED, TOO_SOON, TOO_CLOSE, REJECTED, OUT_OF_ORDER, PAUSED, FULL }

data class PersonalTrackSnapshot(val segments: List<List<PersonalTrackFix>>, val pointCount: Int,
    val estimatedMeters: Double, val paused: Boolean, val full: Boolean)

class PersonalTrackRecorder(private val maxPoints: Int = 10_000) {
    init { require(maxPoints in 1..10_000) }
    private val segments = ArrayList<MutableList<PersonalTrackFix>>()
    private var count = 0
    private var distance = 0.0
    private var lastSeen: Long? = null
    private var lastNow: Long? = null
    private var gap = true
    private var paused = false
    internal val recordedCount: Int get() = count
    internal val isFull: Boolean get() = count >= maxPoints

    /** Seed only from the decoded store. Never bridge the gap to the first new fix. */
    internal fun seedPaused(saved: PersonalTrackSnapshot, requestedAtNanos: Long) {
        check(count == 0 && segments.isEmpty())
        require(!saved.full && saved.pointCount in 1 until maxPoints)
        require(saved.segments.isNotEmpty() && saved.segments.all { it.isNotEmpty() } &&
            saved.segments.sumOf { it.size.toLong() } == saved.pointCount.toLong())
        require(saved.estimatedMeters.isFinite() && saved.estimatedMeters >= 0.0)
        val last = saved.segments.last().last().elapsedNanos
        require(requestedAtNanos >= last) { "Время устройства сброшено. Начните новый трек." }
        segments.addAll(saved.segments.map { it.toMutableList() })
        count = saved.pointCount
        distance = saved.estimatedMeters
        lastNow = requestedAtNanos
        lastSeen = requestedAtNanos
        pause()
    }

    /** Call on the same owner when the user pauses, permission is lost or the provider stops. */
    fun markGap() { gap = true }
    fun pause() { paused = true; markGap() }
    fun resume() { paused = false; markGap() }

    /** Times must be from the same monotonic clock and boot, not wall-clock timestamps. */
    fun observe(fix: PersonalTrackFix, nowNanos: Long): PersonalTrackDecision {
        return when {
            isFull -> PersonalTrackDecision.FULL
            paused -> PersonalTrackDecision.PAUSED
            else -> observeActive(fix, nowNanos)
        }
    }

    private fun observeActive(fix: PersonalTrackFix, nowNanos: Long): PersonalTrackDecision {
        val t = fix.elapsedNanos
        if (nowNanos < 0 || lastNow?.let { nowNanos < it } == true || t !in 0..nowNanos) {
            markGap(); return PersonalTrackDecision.REJECTED
        }
        lastNow = nowNanos
        if (lastSeen?.let { t <= it } == true) return PersonalTrackDecision.OUT_OF_ORDER
        if (!fix.isUsableAt(nowNanos)) {
            markGap(); return PersonalTrackDecision.REJECTED
        }
        if (lastSeen?.let { t - it > MAX_GAP } == true) markGap()
        lastSeen = t
        val previous = segments.lastOrNull()?.lastOrNull()
        val decision = if (!gap && previous != null) extendSegment(previous, fix)
            else {
                segments.add(ArrayList())
                PersonalTrackDecision.RECORDED
            }
        if (decision == PersonalTrackDecision.RECORDED) {
            segments.last().add(fix)
            count++
            gap = false
        }
        return decision
    }

    private fun extendSegment(previous: PersonalTrackFix, fix: PersonalTrackFix): PersonalTrackDecision {
        if (fix.elapsedNanos - previous.elapsedNanos < MIN_INTERVAL) return PersonalTrackDecision.TOO_SOON
        val leg = OfflineGeodesy.leg(previous.coordinates, fix.coordinates) ?: run {
            markGap()
            return PersonalTrackDecision.REJECTED
        }
        // Avoid accumulating stationary jitter; this is a heuristic, not a confidence guarantee.
        val threshold = maxOf(MIN_MOVEMENT_METERS, previous.accuracyMeters.toDouble(), fix.accuracyMeters.toDouble())
        return if (leg.meters < threshold) PersonalTrackDecision.TOO_CLOSE else {
            distance += leg.meters
            PersonalTrackDecision.RECORDED
        }
    }

    /** Detached copies: subsequent recording cannot mutate an earlier snapshot. */
    fun snapshot() = PersonalTrackSnapshot(segments.map { it.toList() }, count, distance, paused, count >= maxPoints)

    private companion object {
        const val MAX_GAP = 60_000_000_000L
        const val MIN_INTERVAL = 5_000_000_000L
    }
}

/** Screen-only sanity check for terrestrial fixes. Never infer speed across a recording gap. */
internal fun implausibleLiveLeg(previous: PersonalTrackFix?, next: PersonalTrackFix): Boolean {
    if (previous == null) return false
    val dt = next.elapsedNanos - previous.elapsedNanos
    if (dt !in 1L..60_000_000_000L) return false
    val meters = OfflineGeodesy.leg(previous.coordinates, next.coordinates)?.meters ?: return true
    val lowerBound = meters - previous.accuracyMeters - next.accuracyMeters
    return lowerBound > 120.0 * (dt / 1e9)
}
