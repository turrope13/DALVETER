package ru.dikora.app.data.connect

import java.time.Instant

/** Foreground-only controller. No scheduling or notifications outside its caller. */
class ConnectMonitor(private val dogId: String, zone: ConnectZone? = null) {
    private val sessions = ConnectSessions()
    private var handle: ConnectSessions.Handle? = null
    private val zoneMonitor = zone?.let { ZoneMonitor(it, dogId) }
    private var previouslyFresh = false
    private var stopped = false
    var failures = 0; private set
    fun nextDelaySeconds(): Long = (10L shl failures.coerceIn(0, 3)).coerceAtMost(60)
    enum class Event { FIX_LOST, FIX_RESTORED, ZONE_EXIT, ZONE_ENTER }
    data class Result(val snapshot: TelemetrySnapshot?, val events: List<Event>)
    fun snapshot(now: Instant): TelemetrySnapshot? = sessions.snapshot(dogId, now)
    fun tick(now: Instant): Result {
        val sample = snapshot(now)
        val fresh = sample?.status == FixStatus.FRESH && sample.sourceOpen
        val events = if (!fresh && previouslyFresh && !stopped) listOf(Event.FIX_LOST) else emptyList()
        if (!fresh) { previouslyFresh = false; zoneMonitor?.reset() }
        return Result(sample, events)
    }
    fun received(rows: List<TraccarFix>, now: Instant): Result {
        if (stopped) return Result(snapshot(now), emptyList())
        val events = tick(now).events.toMutableList()
        failures = 0
        val candidates = rows.asSequence().filter { it.fix.dogId == dogId && it.fix.kind == FeedKind.LIVE && it.fix.status(now) == FixStatus.FRESH }
             .toList()
        val newest = candidates.maxOfOrNull { requireNotNull(it.fix.point.time) }
        val latest = candidates.filter { it.fix.point.time == newest }.distinct().singleOrNull()
        if (latest != null) {
            val hadPosition = snapshot(now) != null
            val h = handle ?: sessions.start("traccar", FeedKind.LIVE, setOf(dogId)).also { handle = it }
            if (sessions.accept(h, latest.fix, now)) {
                if (!previouslyFresh && hadPosition) events += Event.FIX_RESTORED
                previouslyFresh = true
                val sample = requireNotNull(snapshot(now))
                zoneMonitor?.observe(sample, now, latest.accuracyMeters)?.let { transition ->
                    events += if (transition.side == ZoneSide.OUTSIDE) Event.ZONE_EXIT else Event.ZONE_ENTER
                }
            }
        }
        return Result(snapshot(now), events)
    }
    fun failed(now: Instant): Result {
        if (stopped) return Result(snapshot(now), emptyList())
        failures = (failures + 1).coerceAtMost(3)
        handle?.let { sessions.stop(it) }; handle = null
        return tick(now)
    }
    fun stop() { stopped = true; sessions.stopAll(); handle = null; previouslyFresh = false; zoneMonitor?.reset() }
}
