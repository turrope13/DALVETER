package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID
import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

/** Ephemeral observation only; never a durable receipt, delivery confirmation or resolution. */
internal enum class SafetyCurrentReconciliationOutcome { UNRESOLVED, CURRENT_REQUESTS_VERIFIED }

/** Shared only by the independent generic notice request and the scoped current-plan worker. */
internal object SafetyDeferredRecoverySerialization { val lock = Any() }

/**
 * Unused, explicit Phase4B attempt: current requests only, no marker/notice writes or resolution.
 * The caller's generation selects expected pending work, never grants authority.
 */
internal class SafetyDeferredCurrentPlanReconciler(context: Context) {
    private val app = context.applicationContext

    fun attempt(expectedGeneration: UUID): SafetyCurrentReconciliationOutcome =
        SafetyCurrentRecoveryScope.attempt(app, expectedGeneration)
}

/**
 * Nonreturned private-constructor observation scope. Only the actual worker opens it under its
 * own normal lease and serialization; no external caller can supply a permissive guard.
 * This is not a restore permit, receipt or transferable authority.
 */
internal class SafetyCurrentRecoveryScope private constructor(
    private val terminalProbe: SafetyDeferredReconciliationEligibility,
    private val terminal: SafetyDeferredReconciliationEligibility.TerminalObservation,
    private val markerStore: SafetyDeferredMarkerStore,
    private val pending: SafetyDeferredMarkerStore.PendingEligibilityObservation
) {
    private var open = true
    private var resolutionStarted = false
    private var published = false

    /** Only the actual owned resolution attempt enables completion; never returned. */
    private var resolving = false
    internal fun terminalUnchanged(): Boolean = open && resolving &&
        terminalProbe.observeTerminal() == terminal

    private fun completeCurrentRequests(
        sameCurrentAndPermission: () -> Boolean
    ): SafetyCurrentResolutionOutcome {
        if (!open || !resolving || resolutionStarted || !stillReady() || !sameCurrentAndPermission())
            return SafetyCurrentResolutionOutcome.UNRESOLVED
        resolutionStarted = true
        return markerStore.publishCurrentResolution(this, pending, terminal, sameCurrentAndPermission)
    }

    /** Marker publication requires this live, one-shot scope and exact captured observations. */
    internal fun matchesCompletion(
        expectedPending: SafetyDeferredMarkerStore.PendingEligibilityObservation,
        expectedTerminal: SafetyDeferredReconciliationEligibility.TerminalObservation
    ): Boolean = open && resolving && resolutionStarted && !published &&
        pending == expectedPending && terminal == expectedTerminal

    internal fun notePublicationPossible() { published = true }
    internal fun failureOutcome(): SafetyCurrentResolutionOutcome =
        if (published) SafetyCurrentResolutionOutcome.UNCONFIRMED else SafetyCurrentResolutionOutcome.UNRESOLVED


    fun stillReady(): Boolean = if (!open || published) false else try {
        terminalProbe.observeTerminal() == terminal &&
            markerStore.observePendingForEligibility() == pending &&
            terminalProbe.observeTerminal() == terminal
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    companion object {
        internal fun resolve(app: Context, expectedGeneration: UUID): SafetyCurrentResolutionOutcome {
            val lease = LocalRestoreWriteBarrier.instance.tryWriter()
                ?: return SafetyCurrentResolutionOutcome.UNRESOLVED
            return lease.use {
                synchronized(SafetyDeferredRecoverySerialization.lock) {
                    var owned: SafetyCurrentRecoveryScope? = null
                    try {
                        val terminalProbe = SafetyDeferredReconciliationEligibility(app)
                        val terminal = terminalProbe.observeTerminal()
                            ?: return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
                        val markerStore = SafetyDeferredMarkerStore(app)
                        val pending = markerStore.observePendingForEligibility()
                            ?: return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
                        if (pending.generation != expectedGeneration)
                            return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
                        val scope = SafetyCurrentRecoveryScope(terminalProbe, terminal, markerStore, pending)
                        owned = scope
                        scope.resolving = true
                        if (!scope.stillReady()) return@synchronized SafetyCurrentResolutionOutcome.UNRESOLVED
                        SafetyReminderScheduler(app).resolveCurrentRecoveryRequests(scope, scope::completeCurrentRequests)
                    } catch (cancelled: CancellationException) {
                        if (owned?.published == true) SafetyCurrentResolutionOutcome.UNCONFIRMED else throw cancelled
                    } catch (_: Exception) {
                        owned?.failureOutcome() ?: SafetyCurrentResolutionOutcome.UNRESOLVED
                    } finally {
                        owned?.open = false
                    }
                }
            }
        }

        internal fun attempt(app: Context, expectedGeneration: UUID): SafetyCurrentReconciliationOutcome {
            val lease = LocalRestoreWriteBarrier.instance.tryWriter()
                ?: return SafetyCurrentReconciliationOutcome.UNRESOLVED
            return lease.use {
                synchronized(SafetyDeferredRecoverySerialization.lock) {
                    try {
                        // Independent fresh observations under this actual lease, never the prior
                        // read-only eligibility enum as authority.
                        val terminalProbe = SafetyDeferredReconciliationEligibility(app)
                        val terminal = terminalProbe.observeTerminal()
                            ?: return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
                        val markerStore = SafetyDeferredMarkerStore(app)
                        val pending = markerStore.observePendingForEligibility()
                            ?: return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
                        if (pending.generation != expectedGeneration)
                            return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
                        val scope = SafetyCurrentRecoveryScope(terminalProbe, terminal, markerStore, pending)
                        try {
                            if (!scope.stillReady()) return@synchronized SafetyCurrentReconciliationOutcome.UNRESOLVED
                            SafetyReminderScheduler(app).verifyCurrentRecoveryRequests(scope)
                        } finally {
                            scope.open = false
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        SafetyCurrentReconciliationOutcome.UNRESOLVED
                    }
                }
            }
        }
    }
}
