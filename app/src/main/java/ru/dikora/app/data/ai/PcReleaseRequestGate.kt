package ru.dikora.app.data.ai

import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Supplied by future independent policy owner, never by the remote server. Epoch advances on every consent change. */
internal class PcReleaseRequestPolicy(val trust: PcReleaseTrust?, val envelope: PcReleaseEnvelope?,
    val consentGranted: Boolean, val consentEpoch: Long) {
    override fun toString() = "PcReleaseRequestPolicy(redacted)"
}

/** Starts one logical request against a live policy and clock. No transport or graph wiring. */
internal class PcReleaseRequestGate private constructor(private val beginLease: () -> PcReleaseRequestLease?) {
    internal constructor(applicationId: String, debug: Boolean,
        current: () -> PcReleaseRequestPolicy?, now: () -> Long) :
        this({ PcReleaseRequestLease.begin(applicationId,debug,current,now) })

    /** Only atomic snapshots and a trusted clock may be evaluated under the durable writer lock. */
    internal constructor(applicationId: String, debug: Boolean,
        current: AtomicReference<PcReleaseRequestPolicy?>, clock: AtomicLong? = null) :
        this({ PcReleaseRequestLease.beginAtomic(applicationId,debug,current,clock) })

    fun begin(): PcReleaseRequestLease? = beginLease()
}

/** One route issuance and commit admission; each network/read boundary must explicitly recheck. */
internal class PcReleaseRequestLease private constructor(
    private val applicationId: String, private val debug: Boolean,
    private val current: () -> PcReleaseRequestPolicy?, private val now: () -> Long,
    private val initial: PcReleaseRequestPolicy, private val route: PcHttpsRouteConfig,
    private var lastObserved: Long,
    private val storageCommitSafe: Boolean
) {
    private var denied = false
    private var issued = false
    private var networkAdmitted = false
    private var consumed = false

    @Synchronized fun routeForRequest(): PcHttpsRouteConfig? {
        if (consumed || !stillCurrent() || issued) return null
        issued = true
        return route
    }

    @Synchronized fun checkCurrent(): Boolean = !consumed && stillCurrent() && issued

    @Synchronized fun beforeNetwork(): Boolean {
        if (consumed || !stillCurrent() || !issued) return false
        networkAdmitted = true
        return true
    }

    @Synchronized fun beforeCommit(): Boolean {
        if (consumed || !stillCurrent() || !issued || !networkAdmitted) return false
        consumed = true
        return true
    }

    // Reject callback-only leases before acquiring their monitor, as their callbacks may read storage.
    fun beforeStorageCommit(): Boolean = storageCommitSafe && beforeCommit()

    private fun stillCurrent(): Boolean {
        if (denied) return false
        val valid = try {
            val latest = current()
            val observed = now()
            if (observed < lastObserved || latest == null || !samePolicy(initial,latest)) false else {
                val checked = approvedPcServerReleaseConfig(applicationId,debug,latest.trust,latest.envelope,observed)
                if (checked == null) false else {
                    lastObserved = observed
                    true
                }
            }
        } catch (cancelled: CancellationException) { denied = true; throw cancelled }
        catch (_: Exception) { false }
        if (!valid) denied = true
        return valid
    }

    override fun toString() = "PcReleaseRequestLease(redacted)"

    companion object {
        internal fun begin(applicationId: String, debug: Boolean, current: () -> PcReleaseRequestPolicy?,
            now: () -> Long): PcReleaseRequestLease? = beginImpl(applicationId,debug,current,now,false)

        internal fun beginAtomic(applicationId: String, debug: Boolean,
            current: AtomicReference<PcReleaseRequestPolicy?>, clock: AtomicLong?): PcReleaseRequestLease? =
            beginImpl(applicationId,debug,current::get,{ clock?.get() ?: System.currentTimeMillis() },true)

        private fun beginImpl(applicationId: String, debug: Boolean, current: () -> PcReleaseRequestPolicy?,
            now: () -> Long, storageCommitSafe: Boolean): PcReleaseRequestLease? = try {
            val policy = current()
            if (policy == null || !policy.consentGranted || policy.consentEpoch < 0L) null else {
                val observed = now()
                val route = approvedPcServerReleaseConfig(applicationId,debug,policy.trust,policy.envelope,observed)
                if (route == null) null else PcReleaseRequestLease(applicationId,debug,current,now,policy,route,observed,storageCommitSafe)
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null }
    }
}

private fun samePolicy(a: PcReleaseRequestPolicy, b: PcReleaseRequestPolicy): Boolean {
    if (!a.consentGranted || !b.consentGranted || a.consentEpoch != b.consentEpoch) return false
    val at = a.trust ?: return false
    val bt = b.trust ?: return false
    if (at.revision != bt.revision || at.ownerPublicKey != bt.ownerPublicKey) return false
    val ae = a.envelope ?: return false
    val be = b.envelope ?: return false
    return ae.revision == be.revision && ae.notBefore == be.notBefore && ae.expires == be.expires &&
        ae.directory == be.directory && ae.authority == be.authority && ae.suffix == be.suffix &&
        ae.serverPublicKey == be.serverPublicKey && ae.proof == be.proof
}
