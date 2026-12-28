package ru.dikora.app.data.ai

import java.net.URI

/** Supplied only by a future independently approved application build pin, never a response or preference. */
internal class PcReleaseTrust(val revision: Long, val ownerPublicKey: String) {
    override fun toString() = "PcReleaseTrust(redacted)"
}
internal class PcReleaseEnvelope(val revision: Long, val notBefore: Long, val expires: Long,
    val directory: String, val authority: String, val suffix: String,
    val serverPublicKey: String, val proof: String) {
    override fun toString() = "PcReleaseEnvelope(redacted)"
}

private val releaseDns = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")

/** Pure verification; no storage/identity/network. Call for each future admission, not a forever grant. */
internal fun approvedPcServerReleaseConfig(applicationId: String, debug: Boolean, trust: PcReleaseTrust?,
    envelope: PcReleaseEnvelope?, now: Long): PcHttpsRouteConfig? {
    return null
}
