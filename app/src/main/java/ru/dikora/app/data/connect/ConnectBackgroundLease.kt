package ru.dikora.app.data.connect

import java.util.UUID

/** A single in-memory session. Monotonic time avoids wall-clock jumps. */
class ConnectBackgroundLease(private val durationMs: Long = 7_200_000, private val launchMs: Long = 30_000) {
    init { require(durationMs in 1..7_200_000 && launchMs in 1..30_000) }
    enum class Phase { PENDING, RUNNING, STOPPING }
    data class Lease(val id: String, val dogId: String, val startedAt: Long, val phase: Phase)
    private var current: Lease? = null
    @Synchronized fun current(): Lease? = current
    @Synchronized fun reserve(dogId: String, now: Long): Lease? {
        require(dogId.matches(Regex("[A-Za-z0-9-]{1,64}")) && now >= 0)
        if (current != null) return null
        return Lease(UUID.randomUUID().toString(),dogId,now,Phase.PENDING).also { current=it }
    }
    @Synchronized fun claim(id: String, now: Long): Boolean {
        val v=current ?: return false
        if(v.id!=id || v.phase!=Phase.PENDING || now-v.startedAt !in 0 until launchMs) return false
        current=v.copy(phase=Phase.RUNNING); return true
    }
    @Synchronized fun active(id: String, now: Long): Boolean = current?.let { it.id==id && it.phase==Phase.RUNNING && now-it.startedAt in 0 until durationMs } == true
    @Synchronized fun stop(id: String): Boolean {
        val v=current ?: return false
        if(v.id!=id) return false
        current=v.copy(phase=Phase.STOPPING); return true
    }
    @Synchronized fun release(id: String): Boolean {
        if(current?.id!=id) return false
        current=null; return true
    }
}
