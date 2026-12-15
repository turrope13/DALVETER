package ru.dikora.app.data.connect

import java.io.Closeable
import java.util.UUID
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

/** A single in-memory session. Admission lasts from reservation until the
 * owner confirms all work has stopped. Monotonic time avoids wall-clock jumps. */
class ConnectBackgroundLease(
    private val durationMs: Long = 7_200_000,
    private val launchMs: Long = 30_000,
    private val acquireWriter: () -> Closeable? = { LocalRestoreWriteBarrier.instance.tryWriter() }
) {
    init { require(durationMs in 1..7_200_000 && launchMs in 1..30_000) }
    enum class Phase { PENDING, RUNNING, STOPPING }
    data class Lease(val id: String, val dogId: String, val startedAt: Long, val phase: Phase)
    private var current: Lease? = null
    private var writer: Closeable? = null
    private var claimed = false

    @Synchronized fun current(): Lease? = current

    @Synchronized fun reserve(dogId: String, now: Long): Lease? {
        require(dogId.matches(Regex("[A-Za-z0-9-]{1,64}")) && now >= 0)
        if (current != null) return null
        val next = Lease(UUID.randomUUID().toString(), dogId, now, Phase.PENDING)
        writer = acquireWriter() ?: return null
        claimed = false
        current = next
        return next
    }

    @Synchronized fun claim(id: String, now: Long): Boolean {
        val v = current ?: return false
        if (v.id != id || v.phase != Phase.PENDING || now < v.startedAt || now - v.startedAt >= launchMs) return false
        claimed = true
        current = v.copy(phase = Phase.RUNNING)
        return true
    }

    @Synchronized fun active(id: String, now: Long): Boolean = current?.let {
        it.id == id && it.phase == Phase.RUNNING && now >= it.startedAt && now - it.startedAt < durationMs
    } == true

    @Synchronized fun stop(id: String): Boolean {
        val v = current ?: return false
        if (v.id != id) return false
        current = v.copy(phase = Phase.STOPPING)
        return true
    }

    /** Only an unclaimed launch can expire without a worker-completion signal. */
    @Synchronized fun expireUnclaimed(id: String, now: Long): Boolean {
        val v = current ?: return false
        if (v.id != id || claimed || now < v.startedAt || now - v.startedAt < launchMs) return false
        return release(id)
    }

    /** Reject a failed launch without releasing an already claimed owner. */
    @Synchronized fun discardUnclaimed(id: String): Boolean {
        if (claimed) return false
        return release(id)
    }

    /** A claimed session may be released only after all of its work is quiescent. */
    @Synchronized fun release(id: String): Boolean {
        if (current?.id != id) return false
        writer?.close()
        writer = null
        claimed = false
        current = null
        return true
    }
}
