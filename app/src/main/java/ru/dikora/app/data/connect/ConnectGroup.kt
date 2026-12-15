package ru.dikora.app.data.connect

import java.time.Instant

/** One server, explicit one-to-one device bindings. Immutable for a session. */
class ConnectGroup(bindings: Map<Long, String>, zones: Map<String, ConnectZone> = emptyMap()) {
    val bindings = bindings.toMap()
    val zones = zones.toMap()
    init {
        TraccarDecoder(this.bindings) // same ID constraints as the decoder
        require(this.zones.keys.all { it in this.bindings.values })
    }
    val dogs: List<String> = this.bindings.values.toList()
}

/** Called by a single owner; each dog maintains its own freshness and zone state. */
class ConnectGroupMonitor(group: ConnectGroup) {
    private val monitors = group.dogs.associateWith { ConnectMonitor(it, group.zones[it]) }
    data class Alert(val dogId: String, val event: ConnectMonitor.Event)
    data class Result(val snapshots: Map<String, TelemetrySnapshot?>, val alerts: List<Alert>) {
        val freshCount get() = snapshots.values.count { it?.status == FixStatus.FRESH && it.sourceOpen }
    }
    private fun collect(operation: (String, ConnectMonitor) -> ConnectMonitor.Result): Result {
        val results = monitors.mapValues { (id, monitor) -> operation(id, monitor) }
        return Result(results.mapValues { it.value.snapshot }, results.flatMap { (id, result) -> result.events.map { Alert(id, it) } })
    }
    fun tick(now: Instant): Result = collect { _, monitor -> monitor.tick(now) }
    fun received(rows: List<TraccarFix>, now: Instant): Result {
        val byDog = rows.groupBy { it.fix.dogId }
        return collect { id, monitor -> monitor.received(byDog[id].orEmpty(), now) }
    }
    fun failed(now: Instant): Result = collect { _, monitor -> monitor.failed(now) }
    fun nextDelaySeconds(): Long = monitors.values.maxOf { it.nextDelaySeconds() }
    fun stop() = monitors.values.forEach { it.stop() }
}
