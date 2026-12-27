package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID

/** Read-only coarse UI signal. Never confirms alarm delivery or authorizes restore. */
internal enum class SafetyRecoveryStatus { CHECKING, PENDING, CLEAR }
internal enum class SafetyDeferredReason { UNSAFE_JOURNAL, UNKNOWN_JOURNAL, NORMAL_ADMISSION_UNAVAILABLE }
internal enum class SafetyDeferredMarkOutcome { CREATED, COALESCED, UNRESOLVED }

/**
 * Isolated deny-default contract. Not wired to any receiver, UI, alarm or restore.
 * A later implementation must use only the independent noBackupFilesDir marker.
 */
internal class SafetyDeferredMarkerStore(context: Context) {
    private val appContext = context.applicationContext

    @Suppress("UNUSED_PARAMETER")
    fun mark(reason: SafetyDeferredReason): SafetyDeferredMarkOutcome = SafetyDeferredMarkOutcome.UNRESOLVED

    fun status(): SafetyRecoveryStatus = SafetyRecoveryStatus.CHECKING

    /** Eligibility is not reconciliation evidence and must never clear the marker. */
    @Suppress("UNUSED_PARAMETER")
    fun eligibleForFreshReconciliation(generation: UUID): Boolean = false
}
