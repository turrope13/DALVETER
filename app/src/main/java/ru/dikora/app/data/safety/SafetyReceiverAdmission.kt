package ru.dikora.app.data.safety

import android.content.Context
import java.nio.file.Path
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.RestoreOperationJournal
import ru.dikora.app.data.backup.RestoreStartupAssessment
import ru.dikora.app.data.backup.RestoreStartupDecision
import ru.dikora.app.data.backup.RestoreStartupPolicy
import ru.dikora.app.data.backup.checkedRestoreRoot

/**
 * Receiver-only admission. No replay, reconciliation completion, restore authority or plan writes.
 * A cooperating restore writer cannot take exclusive admission while the normal lease is held.
 * Fresh journal comparisons bound the observed effect; arbitrary raw/cross-process writers are
 * not serialized by the process-local lease.
 */
internal class SafetyReceiverAdmission private constructor(
    private val context: Context,
    private val initial: JournalSnapshot
) {
    private var deferred: SafetyDeferredReason? = null

    /** Call before opening Safety storage and again under the scheduler monitor before effects. */
    fun stillReady(): Boolean {
        if (deferred != null) return false
        val current = inspect(context)
        if (current == initial && current.assessment.decision == RestoreStartupDecision.NO_PENDING_OPERATION)
            return true
        deferred = blockedReason(current)
        return false
    }

    private data class JournalSnapshot(val root: Path?, val assessment: RestoreStartupAssessment)

    companion object {
        /** Do not invoke work on denied/uncertain admission. Always unwind the lease before deferral. */
        fun run(context: Context, work: (SafetyReceiverAdmission) -> Unit) {
            val app = context.applicationContext
            var reason: SafetyDeferredReason? = null
            try {
                val lease = LocalRestoreWriteBarrier.instance.tryWriter()
                if (lease == null) {
                    reason = SafetyDeferredReason.NORMAL_ADMISSION_UNAVAILABLE
                    return
                }
                lease.use {
                    val initial = inspect(app)
                    if (initial.assessment.decision != RestoreStartupDecision.NO_PENDING_OPERATION) {
                        reason = blockedReason(initial)
                        return
                    }
                    val admission = SafetyReceiverAdmission(app, initial)
                    try {
                        work(admission)
                    } finally {
                        reason = admission.deferred
                    }
                }
            } finally {
                // No scheduler monitor or normal lease held while persisting independent metadata
                // and requesting the separate generic recovery notice. Failure never resumes work.
                reason?.let { defer(app, it) }
            }
        }

        private fun inspect(context: Context): JournalSnapshot = try {
            val root = checkedRestoreRoot(context.filesDir)
            val actual = RestoreStartupPolicy.inspect(RestoreOperationJournal(root.toFile()))
            check(checkedRestoreRoot(context.filesDir) == root)
            JournalSnapshot(root, actual)
        } catch (_: Exception) {
            JournalSnapshot(null, RestoreStartupAssessment(RestoreStartupDecision.JOURNAL_UNREADABLE))
        }

        private fun blockedReason(snapshot: JournalSnapshot): SafetyDeferredReason =
            when (snapshot.assessment.decision) {
                RestoreStartupDecision.PREPARATION_INTERRUPTED, RestoreStartupDecision.RECOVERY_REQUIRED ->
                    SafetyDeferredReason.UNSAFE_JOURNAL
                else -> SafetyDeferredReason.UNKNOWN_JOURNAL
            }

        private fun defer(context: Context, reason: SafetyDeferredReason) {
            try {
                synchronized(SafetyDeferredRecoverySerialization.lock) {
                    when (SafetyDeferredMarkerStore(context).mark(reason)) {
                        SafetyDeferredMarkOutcome.CREATED, SafetyDeferredMarkOutcome.COALESCED ->
                            SafetyDeferredRecoveryNotice(context).request()
                        SafetyDeferredMarkOutcome.UNRESOLVED -> Unit
                    }
                }
            } catch (_: Exception) {
                // The ordinary receiver path remains blocked even if the independent marker or
                // recovery notice cannot be confirmed. No claim of notification delivery or clear.
            }
        }
    }
}
