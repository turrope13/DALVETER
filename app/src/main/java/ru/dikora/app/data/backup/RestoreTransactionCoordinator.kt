package ru.dikora.app.data.backup

import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Experimental adapter contract. No production implementation exists.
 * The caller must establish isolation for stores outside the pilot barrier
 * and keep all stores closed if blocked or recovery is required.
 */
internal interface RestoreExecutionSession {
    val operationId: UUID
    fun isolationStillHeld(): Boolean
    fun verifyCheckpoint(role: RestoreCheckpointRole): RestoreCheckpointVerification
    fun applyCheckpoint(role: RestoreCheckpointRole)
    fun verifyLiveAgainst(role: RestoreCheckpointRole): Boolean
}

internal sealed interface RestoreExecutionOutcome {
    data class Terminal(val record: RestoreOperationJournal.Record) : RestoreExecutionOutcome
    data class Blocked(val reason: String) : RestoreExecutionOutcome
}

/** Experimental synchronous coordinator. Run on a worker thread with an isolated session. */
internal class RestoreTransactionCoordinator(private val journal: RestoreOperationJournal) {
    fun execute(session: RestoreExecutionSession, recoverInterrupted: Boolean = true): RestoreExecutionOutcome {
        // Reject concurrent and reentrant calls even across coordinator instances.
        // This is supplementary to the caller's exclusive store isolation.
        if (!executing.compareAndSet(false, true))
            return RestoreExecutionOutcome.Blocked("Another restore execution is active")
        try {
            val operationId = session.operationId
            // Own the genuine in-process pilot lease. A session's self-reported
            // isolation cannot substitute for excluding participating writers.
            val admission = LocalRestoreWriteBarrier.instance.tryExclusive()
                ?: return RestoreExecutionOutcome.Blocked("Participating storage writer or exclusive operation is active")
            return admission.use { executeAdmitted(session, recoverInterrupted, operationId, admission) }
        } finally {
            executing.set(false)
        }
    }

    private fun executeAdmitted(
        session: RestoreExecutionSession,
        recoverInterrupted: Boolean,
        operationId: UUID,
        admission: RestoreExclusiveLease
    ): RestoreExecutionOutcome {
        fun admissionHeld(): Boolean =
            session.isolationStillHeld() && session.operationId == operationId && admission.isHeld()
        var enteredApplying = false
        try {
            repeat(8) {
                val record = journal.readForRecovery() ?: return RestoreExecutionOutcome.Blocked("Missing journal")
                if (record.id != operationId) return RestoreExecutionOutcome.Blocked("Operation mismatch")
                if (record.state.isTerminal) return RestoreExecutionOutcome.Terminal(record)
                if (!admissionHeld()) return RestoreExecutionOutcome.Blocked("Isolation not confirmed")
                // An existing APPLYING record is never replayed, even if a caller requests a fresh execution.
                val recovery = recoverInterrupted || (record.state == RestoreJournalPhase.APPLYING && !enteredApplying)
                val input = evidence(record, session, recovery)
                val action = nextRestoreAction(input)
                if (action == RestoreProtocolAction.HOLD) return RestoreExecutionOutcome.Blocked("Required evidence unavailable")

                val next = when (action) {
                    RestoreProtocolAction.APPLY_CANDIDATE, RestoreProtocolAction.RESTORE_BASELINE -> {
                        val role = if (action == RestoreProtocolAction.APPLY_CANDIDATE)
                            RestoreCheckpointRole.CANDIDATE else RestoreCheckpointRole.BASELINE
                        if (!admissionHeld() || journal.readForRecovery() != record)
                            return RestoreExecutionOutcome.Blocked("Operation changed before mutation")
                        val verified = try {
                            session.applyCheckpoint(role)
                            admissionHeld() && session.verifyLiveAgainst(role)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            false
                        }
                        if (!admissionHeld() || journal.readForRecovery() != record)
                            return RestoreExecutionOutcome.Blocked("Isolation or journal changed during mutation")
                        // Only accept live verification from this invocation and this role.
                        nextRestoreAction(evidence(record, session, false).copy(
                            liveResult = if (verified) RestoreLiveResult.VERIFIED else RestoreLiveResult.FAILED_OR_UNCERTAIN,
                            liveEvidence = if (verified) RestoreLiveEvidence(operationId, role) else null
                        )).targetPhase()
                    }
                    else -> action.targetPhase()
                } ?: return RestoreExecutionOutcome.Blocked("No safe journal transition")

                if (!admissionHeld() || journal.readForRecovery() != record)
                    return RestoreExecutionOutcome.Blocked("Operation changed before transition")
                val persisted = journal.transitionForRecovery(record, next)
                if (!admissionHeld() || journal.readForRecovery() != persisted)
                    return RestoreExecutionOutcome.Blocked("Transition or isolation not confirmed")
                if (next == RestoreJournalPhase.APPLYING) enteredApplying = true
                if (next.isTerminal) return RestoreExecutionOutcome.Terminal(persisted)
                // Never loop on a failed rollback in the same attempt.
                if (next == RestoreJournalPhase.RECOVERY_REQUIRED)
                    return RestoreExecutionOutcome.Blocked("Manual recovery required")
            }
            return RestoreExecutionOutcome.Blocked("Transition limit reached")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // An uncertain journal or adapter failure is not permission to continue.
            return RestoreExecutionOutcome.Blocked("Restore operation could not be confirmed")
        }
    }

    private companion object {
        val executing = AtomicBoolean(false)
    }

    private fun evidence(
        record: RestoreOperationJournal.Record,
        session: RestoreExecutionSession,
        recovery: Boolean
    ): RestoreProtocolInput {
        fun verify(role: RestoreCheckpointRole): RestoreCheckpointEvidence {
            val result = try {
                session.verifyCheckpoint(role)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                RestoreCheckpointVerification(false)
            }
            return RestoreCheckpointEvidence(record.id, role, result)
        }
        return RestoreProtocolInput(record, verify(RestoreCheckpointRole.BASELINE),
            verify(RestoreCheckpointRole.CANDIDATE), session.isolationStillHeld(), recovery)
    }
}
