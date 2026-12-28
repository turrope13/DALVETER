package ru.dikora.app.data.ai

/** Supplied by future independent policy owner, never by the remote server. Epoch advances on every consent change. */
internal class PcReleaseRequestPolicy(val trust: PcReleaseTrust?, val envelope: PcReleaseEnvelope?,
    val consentGranted: Boolean, val consentEpoch: Long) {
    override fun toString() = "PcReleaseRequestPolicy(redacted)"
}

/** Test-first seam only. No transport, identity, network, or app graph wiring. */
internal class PcReleaseRequestGate(private val applicationId: String, private val debug: Boolean,
    private val current: () -> PcReleaseRequestPolicy?, private val now: () -> Long) {
    fun begin(): PcReleaseRequestLease? = null
}

internal class PcReleaseRequestLease private constructor() {
    fun routeForRequest(): PcHttpsRouteConfig? = null
    fun beforeNetwork(): Boolean = false
    fun beforeCommit(): Boolean = false
    override fun toString() = "PcReleaseRequestLease(redacted)"
}
