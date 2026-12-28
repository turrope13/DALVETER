package ru.dikora.app.data.safety

import android.content.Context
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.backup.RestoreOperationJournal
import ru.dikora.app.data.backup.RestoreStartupDecision
import ru.dikora.app.data.backup.RestoreStartupPolicy
import ru.dikora.app.data.backup.checkedRestoreRoot
import ru.dikora.app.data.backup.restoreAttributes

/** Read-only observation. This is not a receipt, authority, reconciliation or marker resolution. */
internal enum class SafetyReconciliationEligibility { UNRESOLVED, ELIGIBLE_FOR_FRESH_RECONCILIATION }

/**
 * Unused read-only Phase4A observation. A later actual worker must independently verify its
 * own terminal/current-plan transaction; this result cannot authorize any write or OS effect.
 */
internal class SafetyDeferredReconciliationEligibility(context: Context) {
    private val app = context.applicationContext

    fun assess(expectedGeneration: UUID): SafetyReconciliationEligibility {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return SafetyReconciliationEligibility.UNRESOLVED
        return lease.use {
            try {
                val terminal = observeTerminal() ?: return@use SafetyReconciliationEligibility.UNRESOLVED
                val markerStore = SafetyDeferredMarkerStore(app)
                val marker = markerStore.observePendingForEligibility()
                    ?: return@use SafetyReconciliationEligibility.UNRESOLVED
                if (marker.generation != expectedGeneration) return@use SafetyReconciliationEligibility.UNRESOLVED
                if (observeTerminal() != terminal || markerStore.observePendingForEligibility() != marker ||
                    observeTerminal() != terminal) return@use SafetyReconciliationEligibility.UNRESOLVED
                SafetyReconciliationEligibility.ELIGIBLE_FOR_FRESH_RECONCILIATION
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                SafetyReconciliationEligibility.UNRESOLVED
            }
        }
    }

    internal data class TerminalObservation(
        val root: Path,
        val rootKey: String,
        val record: RestoreOperationJournal.Record
    ) {
        override fun toString(): String = "TerminalObservation"
    }

    /** Read observation only; the worker independently holds its own lease. */
    internal fun observeTerminal(): TerminalObservation? {
        val root = checkedRestoreRoot(app.filesDir)
        val before = restoreAttributes(root)
        check(before.isDirectory)
        val key = requireNotNull(before.fileKey()).toString()
        val actual = RestoreStartupPolicy.inspect(RestoreOperationJournal(root.toFile()))
        val record = actual.record ?: return null // Journal absence is not a recovery terminal.
        if (actual.decision != RestoreStartupDecision.NO_PENDING_OPERATION || !record.state.isTerminal)
            return null
        check(checkedRestoreRoot(app.filesDir) == root)
        val after = restoreAttributes(root)
        check(after.isDirectory && after.fileKey()?.toString() == key)
        return TerminalObservation(root, key, record)
    }
}
