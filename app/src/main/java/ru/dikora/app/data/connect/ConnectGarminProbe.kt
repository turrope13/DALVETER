package ru.dikora.app.data.connect

import java.time.Instant
import java.util.UUID

/** Diagnostic only: ANT broadcast pages do not establish the age of the collar's GPS fix. */
data class GarminObservation(val transmitter: Int, val assetIndex: Int, val latitude: Double, val longitude: Double,
    val lowBattery: Boolean, val gpsLost: Boolean, val communicationLost: Boolean, val observedAt: Instant) {
    // Never use observedAt as the collar fix time; never create a LIVE DogFix here.
    val usableForInspection get() = !gpsLost && !communicationLost
}

enum class GarminReject { INACTIVE, WRONG_WATCH, WRONG_APP, WRONG_ENVELOPE, WRONG_VERSION, WRONG_KIND,
    WRONG_NONCE, WRONG_TRANSMITTER, INVALID_PAGES, TIMEOUT, CLOCK_RESET }

/** Deliberately excludes identifiers, coordinates, nonces and wall-clock timestamps. */
data class GarminProbeReport(val state: GarminProbe.State, val rejected: Map<GarminReject, Int>,
    val durationMs: Long?, val gpsLost: Boolean?, val communicationLost: Boolean?, val lowBattery: Boolean?) {
    fun safeText(): String = buildString {
        appendLine("DALVETER Garmin diagnostic (not live GPS)")
        appendLine("state=$state")
        appendLine("durationMs=${durationMs ?: "unknown"}")
        appendLine("gpsLost=${gpsLost ?: "unknown"}")
        appendLine("communicationLost=${communicationLost ?: "unknown"}")
        appendLine("lowBattery=${lowBattery ?: "unknown"}")
        GarminReject.entries.forEach { appendLine("reject.${it.name}=${rejected[it] ?: 0}") }
    }
}

/** Experimental Asset Tracker page layout, informed by AntAssetTracker (MIT, see integrations/garmin/NOTICE.md). */
object GarminAssetPages {
    fun decode(transmitter: Int, first: List<*>, second: List<*>, received: Instant): GarminObservation? {
        if (transmitter !in 1..65535) return null
        fun bytes(page: List<*>): IntArray? {
            if (page.size != 8) return null
            return IntArray(8) { i -> page[i].exactLong()?.takeIf { it in 0..255 }?.toInt() ?: return null }
        }
        val a = bytes(first) ?: return null
        val b = bytes(second) ?: return null
        val index = a[1] and 31
        if (a[0] != 1 || b[0] != 2 || (b[1] and 31) != index || (a[5] and 64) != 0) return null
        fun degrees(x: Int, y: Int, z: Int, w: Int): Double =
            (x or (y shl 8) or (z shl 16) or (w shl 24)).toDouble() * (180.0 / 2147483648.0)
        val lat = degrees(a[6], a[7], b[2], b[3])
        val lon = degrees(b[4], b[5], b[6], b[7])
        if (lat !in -90.0..90.0) return null
        return GarminObservation(transmitter, index, lat, lon, (a[5] and 8) != 0,
            (a[5] and 16) != 0, (a[5] and 32) != 0, received)
    }
}

/** One explicit challenge, tied to a selected watch and transmitter. No persisted ID or location. */
class GarminProbe(private val nonceFactory: () -> String = { UUID.randomUUID().toString() }) {
    companion object { const val APP_ID = "c02d9e7841bd44bbbf84b25ef6a1a7ec"; const val TIMEOUT_MS = 30_000L; const val MAX_COUNT = 1000 }
    enum class State { IDLE, WAITING, RECEIVED, TIMEOUT, STOPPED }
    private data class Pending(val watch: Long, val transmitter: Int, val nonce: String, val startMs: Long)
    private var pending: Pending? = null
    private val rejected = mutableMapOf<GarminReject, Int>()
    private var duration: Long? = null
    private var flags: Triple<Boolean, Boolean, Boolean>? = null
    @Volatile var state = State.IDLE; private set
    private fun reject(reason: GarminReject): GarminObservation? {
        rejected[reason] = ((rejected[reason] ?: 0) + 1).coerceAtMost(MAX_COUNT)
        return null
    }
    @Synchronized fun report(): GarminProbeReport = GarminProbeReport(state, rejected.toMap(), duration,
        flags?.first, flags?.second, flags?.third)
    @Synchronized fun begin(watchId: Long, transmitter: Int, elapsedMs: Long): Map<String, Any> {
        require(watchId > 0 && transmitter in 1..65535 && elapsedMs >= 0 && pending == null)
        val nonce = nonceFactory(); require(nonce.matches(Regex("[a-zA-Z0-9-]{16,64}")))
        rejected.clear(); duration = null; flags = null
        pending = Pending(watchId, transmitter, nonce, elapsedMs); state = State.WAITING
        return mapOf("version" to 1, "kind" to "assetProbe", "nonce" to nonce, "transmitter" to transmitter)
    }
    @Synchronized fun tick(elapsedMs: Long) {
        val p = pending ?: return
        if (elapsedMs < p.startMs) {
            reject(GarminReject.CLOCK_RESET); pending = null; state = State.TIMEOUT
        } else if (elapsedMs - p.startMs >= TIMEOUT_MS) {
            duration = TIMEOUT_MS; reject(GarminReject.TIMEOUT); pending = null; state = State.TIMEOUT
        }
    }
    @Synchronized fun accept(watchId: Long, appId: String, message: Map<*, *>, elapsedMs: Long, now: Instant): GarminObservation? {
        val waiting = pending != null
        tick(elapsedMs)
        val p = pending ?: return if (waiting) null else reject(GarminReject.INACTIVE)
        if (watchId != p.watch) return reject(GarminReject.WRONG_WATCH)
        if (appId.length !in 32..36 || !APP_ID.equals(appId.replace("-", ""), true)) return reject(GarminReject.WRONG_APP)
        if (message.size != 6) return reject(GarminReject.WRONG_ENVELOPE)
        if (message["version"].exactLong() != 1L) return reject(GarminReject.WRONG_VERSION)
        if (message["kind"] != "assetPages") return reject(GarminReject.WRONG_KIND)
        if (message["nonce"] != p.nonce) return reject(GarminReject.WRONG_NONCE)
        if (message["transmitter"].exactLong() != p.transmitter.toLong()) return reject(GarminReject.WRONG_TRANSMITTER)
        val first = message["first"] as? List<*> ?: return reject(GarminReject.INVALID_PAGES)
        val second = message["second"] as? List<*> ?: return reject(GarminReject.INVALID_PAGES)
        val result = GarminAssetPages.decode(p.transmitter, first, second, now) ?: return reject(GarminReject.INVALID_PAGES)
        duration = elapsedMs - p.startMs; flags = Triple(result.gpsLost, result.communicationLost, result.lowBattery)
        pending = null; state = State.RECEIVED
        return result
    }
    @Synchronized fun stop() { pending = null; state = State.STOPPED }
}
