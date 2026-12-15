package ru.dikora.app.data.armory

/** Main-thread, process-local UI authentication state. No persisted grant. */
internal class ArmoryCredentialSession {
    private var resumed = false
    private var pendingAt: Long? = null
    private var approvedAt: Long? = null
    val pending: Boolean get() = pendingAt != null

    fun resume() { resumed = true }
    fun pause() {
        if (resumed) approvedAt = null
        resumed = false
    }
    fun begin(now: Long): Boolean {
        if (!resumed || pending || now < 0L) return false
        approvedAt = null
        pendingAt = now
        return true
    }
    fun complete(success: Boolean, now: Long) {
        val started = pendingAt ?: return
        pendingAt = null
        approvedAt = if (success && now >= started && now - started < CHALLENGE_MS) now else null
    }
    fun lock() { pendingAt = null; approvedAt = null }
    fun remaining(now: Long): Long {
        val approved = approvedAt ?: return 0L
        if (!resumed || now < approved || now - approved >= SESSION_MS) return 0L
        return SESSION_MS - (now - approved)
    }
    companion object {
        const val CHALLENGE_MS = 120_000L
        const val SESSION_MS = 300_000L
    }
}
