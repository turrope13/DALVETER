package ru.dikora.app.data.ai

/** Single-flight lookup. Store only confirmed public article IDs in process memory. */
internal class R59Connectivity(private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    private val cache = mutableMapOf<String, Long>()
    private var busy = false
    private var resumeAt = 0L
    private var delayMs = 15000L

    @Synchronized fun begin(id: String): Decision {
        val time = now()
        if ((cache[id] ?: 0L) > time) return Decision.CACHED
        if (busy || time < resumeAt) return Decision.OFFLINE
        busy = true
        return Decision.REQUEST
    }

    @Synchronized fun finish(id: String, matched: Boolean, failed: Boolean) {
        busy = false
        if (failed) {
            resumeAt = now() + delayMs
            delayMs = (delayMs * 2).coerceAtMost(60000L)
        } else {
            delayMs = 15000L
            resumeAt = 0L
            if (matched) cache[id] = now() + 600000L
        }
    }

    enum class Decision { REQUEST, CACHED, OFFLINE }
}