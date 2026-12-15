package ru.dikora.app.data.armory

/** Main-thread session tokens prevent stale asynchronous results after backgrounding. */
internal class ArmoryVisibility {
    private var generation = 0L
    var foreground: Boolean = false
        private set

    fun start() { foreground = true }
    fun stop() {
        if (foreground) {
            foreground = false
            generation++
        }
    }

    fun ticket(): Long? = generation.takeIf { foreground }
    fun accepts(ticket: Long?): Boolean = foreground && ticket != null && ticket == generation
}
