package ru.dikora.app.data.connect

import java.time.Instant

/** Owns source lifetimes. Late callbacks cannot reopen a stopped source. */
class ConnectSessions(private val telemetry: ConnectTelemetry = ConnectTelemetry()) {
    class Handle internal constructor(internal val source: String, internal val token: String)
    private val active = mutableMapOf<String, Handle>()
    @Synchronized fun start(source: String, kind: FeedKind, dogs: Set<String>): Handle {
        require(source !in active)
        return Handle(source, telemetry.open(source, kind, dogs)).also { active[source] = it }
    }
    @Synchronized fun accept(handle: Handle, fix: DogFix, now: Instant): Boolean =
        active[handle.source] === handle && telemetry.ingest(handle.source, handle.token, fix, now)
    @Synchronized fun stop(handle: Handle): Boolean {
        if (active[handle.source] !== handle) return false
        active.remove(handle.source)
        return telemetry.close(handle.source, handle.token)
    }
    @Synchronized fun stopAll() { active.values.toList().forEach { stop(it) } }
    @Synchronized fun snapshot(dogId: String, now: Instant, kind: FeedKind? = null): TelemetrySnapshot? = telemetry.snapshot(dogId, now, kind)
    @Synchronized fun history(dogId: String, kind: FeedKind? = null): List<DogFix> = telemetry.history(dogId, kind)
}

/** Custom companion contract, not Garmin proprietary protocol. Demo until hardware is verified. */
class ConnectIqPrototype(bindings: Map<String, String>) {
    private val bindings = bindings.toMap()
    init { require(bindings.size in 1..50 && bindings.keys.all { it.matches(Regex("[A-Za-z0-9_-]{1,80}")) } && bindings.values.toSet().size == bindings.size && bindings.values.all { it.matches(Regex("[A-Za-z0-9-]{1,64}")) }) }
    fun decode(message: Map<*, *>): DogFix? = runCatching {
        require(message["version"].exactLong() == 1L)
        val dog = requireNotNull(bindings[message["device"] as? String])
        val time = Instant.ofEpochSecond(requireNotNull(message["epochSeconds"].exactLong()))
        val lat = requireNotNull(message["latitude"] as? Number).toDouble()
        val lon = requireNotNull(message["longitude"] as? Number).toDouble()
        DogFix(dog, ConnectPoint(lat, lon, time), FeedKind.DEMO, batteryValue(message["batteryPercent"]))
    }.getOrNull()
}
internal fun Any?.exactLong(): Long? = when (this) {
    is Byte, is Short, is Int, is Long -> (this as Number).toLong()
    else -> null
}
internal fun batteryValue(value: Any?): Int? = (value as? Number)?.toDouble()?.takeIf { it.isFinite() && it in 0.0..100.0 }?.toInt()
