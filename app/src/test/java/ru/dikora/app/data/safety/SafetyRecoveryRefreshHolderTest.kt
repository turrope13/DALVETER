package ru.dikora.app.data.safety

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

/** Pure synthetic reducer inputs only. No claim about actual marker correlation or files. */
class SafetyRecoveryRefreshHolderTest {
    private val pending = SafetyRecoveryProjectionState.PENDING
    private val ambiguous = SafetyRecoveryProjectionState.AMBIGUOUS
    private val neutral = SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
    private val resolved = SafetyRecoveryProjectionState.RESOLVED_RECORD
    private val checking = SafetyRecoveryProjectionState.CHECKING
    private val older = UUID.fromString("6b748be1-3000-4b54-b349-31fd777b2301")
    private val newer = UUID.fromString("6b748be1-3000-4b54-b349-31fd777b2302")

    private fun observation(state: SafetyRecoveryProjectionState, generation: UUID? = null) =
        SafetyRecoveryRefreshObservation.fromProjection(state,
            generation?.let { SafetyRecoveryCorrelation.fromProjectionGeneration(it) })

    private fun completeFresh(holder: SafetyRecoveryRefreshHolder, state: SafetyRecoveryProjectionState,
                              generation: UUID? = null) {
        val ticket = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(ticket, observation(state, generation)))
    }

    @Test fun coalescesRepeatedRefreshRequestsAndRunsOnlyOneQueuedObservation() {
        val holder = SafetyRecoveryRefreshHolder()
        val first = requireNotNull(holder.requestRefresh())
        val deferred = holder.requestRefresh()
        println("SAFETY_PHASE4E1_OBSERVED coalesce secondDeferred=${deferred==null} state=${holder.state()} syntheticOnly=true")
        assertNull("SAFETY_PHASE4E1_COALESCE_UNAVAILABLE", deferred)
        assertNull(holder.requestRefresh())
        val queued = requireNotNull(holder.complete(first, observation(neutral)))
        assertNotSame(first, queued)
        // The newer refresh is already owed: no transient optimistic publication.
        assertEquals(checking, holder.state())
        assertNull(holder.complete(first, observation(resolved, older)))
        assertEquals(checking, holder.state())
        assertNull(holder.complete(queued, observation(pending, newer)))
        assertEquals(pending, holder.state())
        println("SAFETY_PHASE4E1_EFFECT coalesce oneQueued=true staleOptimisticIgnored=true latestPending=true")
    }

    @Test fun staleNeutralAndResolvedCompletionsCannotOverrideNewerPending() {
        val holder = SafetyRecoveryRefreshHolder()
        val old = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(old, observation(pending, older)))
        val current = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(current, observation(pending, newer)))
        assertEquals(pending, holder.state())
        assertNull(holder.complete(old, observation(neutral)))
        assertEquals(pending, holder.state())
        assertNull(holder.complete(old, observation(resolved, older)))
        assertEquals(pending, holder.state())
        println("SAFETY_PHASE4E1_CONTROL staleOptimisticIgnored=true latestPending=true syntheticOnly=true")
    }

    @Test fun knownPendingThenMissingEvidenceRemainsUnresolvedUntilOwnResolution() {
        val holder = SafetyRecoveryRefreshHolder()
        completeFresh(holder, pending, older)
        assertEquals(pending, holder.state())
        val refresh = requireNotNull(holder.requestRefresh())
        assertEquals(pending, holder.state()) // Existing warning remains during IO.
        assertNull(holder.complete(refresh, observation(neutral)))
        println("SAFETY_PHASE4E1_OBSERVED missingEvidence state=${holder.state()} syntheticOnly=true")
        assertEquals("SAFETY_PHASE4E1_MISSING_EVIDENCE_UNAVAILABLE", ambiguous, holder.state())
        completeFresh(holder, resolved, older)
        assertEquals(resolved, holder.state())
        println("SAFETY_PHASE4E1_EFFECT missingEvidence unresolvedUntilSameGen=true")
    }

    @Test fun unknownAmbiguityCannotClearWithMissingOrUncorrelatedResolution() {
        val holder = SafetyRecoveryRefreshHolder()
        completeFresh(holder, ambiguous)
        assertEquals(ambiguous, holder.state())
        completeFresh(holder, neutral)
        assertEquals(ambiguous, holder.state())
        completeFresh(holder, resolved, older)
        assertEquals(ambiguous, holder.state())
        completeFresh(holder, pending, older)
        assertEquals(pending, holder.state())
        completeFresh(holder, resolved, older)
        println("SAFETY_PHASE4E1_OBSERVED ambiguity state=${holder.state()} syntheticOnly=true")
        assertEquals("SAFETY_PHASE4E1_AMBIGUITY_RESOLUTION_UNAVAILABLE", resolved, holder.state())
        println("SAFETY_PHASE4E1_EFFECT ambiguity uncorrelatedDenied=true correlatedResolution=true")
    }

    @Test fun newerPendingSurvivesOlderResolutionUntilOwnVerifiedReread() {
        val holder = SafetyRecoveryRefreshHolder()
        val oldTicket = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(oldTicket, observation(pending, older)))
        completeFresh(holder, pending, newer)
        assertEquals(pending, holder.state())
        completeFresh(holder, resolved, older) // Fresh request but wrong correlation.
        assertEquals(pending, holder.state())
        completeFresh(holder, resolved, newer)
        println("SAFETY_PHASE4E1_OBSERVED sameGeneration state=${holder.state()} syntheticOnly=true")
        assertEquals("SAFETY_PHASE4E1_SAME_GEN_RESOLUTION_UNAVAILABLE", resolved, holder.state())
        assertNull(holder.complete(oldTicket, observation(pending, older)))
        assertEquals(resolved, holder.state()) // Stale warning cannot revive an earlier incident.
        println("SAFETY_PHASE4E1_EFFECT sameGeneration wrongGenDenied=true ownGenResolved=true stalePendingIgnored=true")
    }

    @Test fun freshHolderStartsCheckingAndNeutralOrResolvedMustBeFresh() {
        val holder = SafetyRecoveryRefreshHolder()
        assertEquals(checking, holder.state())
        completeFresh(holder, neutral)
        println("SAFETY_PHASE4E1_OBSERVED freshNeutral state=${holder.state()} syntheticOnly=true")
        assertEquals("SAFETY_PHASE4E1_NEUTRAL_UNAVAILABLE", neutral, holder.state())
        val reopened = SafetyRecoveryRefreshHolder()
        assertEquals(checking, reopened.state())
        completeFresh(reopened, resolved, newer)
        assertEquals(resolved, reopened.state())
        assertEquals(checking, SafetyRecoveryRefreshHolder().state())
        println("SAFETY_PHASE4E1_EFFECT freshNeutral noPersistedClear=true independentResolved=true")
    }
}
