package ru.dikora.app.data.connect

/** JVM reference model for the experimental watch page association rule; not RF authentication. */
class GarminPagePair(private val transmitter: Int) {
    init { require(transmitter in 1..65535) }
    private var first: List<Int>? = null
    private var firstMs = 0L
    fun reset() { first = null }
    fun receive(page: List<*>, elapsedMs: Long, now: java.time.Instant): GarminObservation? {
        val prior = first; first = null
        if (elapsedMs < 0 || page.size != 8) return null
        val bytes = page.map { it.exactLong()?.takeIf { n -> n in 0..255 }?.toInt() ?: return null }
        if (bytes[0] == 1 && (bytes[5] and 64) == 0) {
            first = bytes; firstMs = elapsedMs; return null
        }
        if (bytes[0] != 2 || prior == null || elapsedMs < firstMs || elapsedMs - firstMs > 1000L) return null
        return GarminAssetPages.decode(transmitter, prior, bytes, now)
    }
}
