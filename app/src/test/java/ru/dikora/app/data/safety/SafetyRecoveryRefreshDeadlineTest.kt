package ru.dikora.app.data.safety

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

/** Pure presentation state-machine controls only: no clock, IO, storage or real correlation proof. */
class SafetyRecoveryRefreshDeadlineTest {
    private val pending = SafetyRecoveryProjectionState.PENDING
    private val ambiguous = SafetyRecoveryProjectionState.AMBIGUOUS
    private val neutral = SafetyRecoveryProjectionState.NO_RECORDED_INCIDENT
    private val resolved = SafetyRecoveryProjectionState.RESOLVED_RECORD
    private val checking = SafetyRecoveryProjectionState.CHECKING
    private val gen = SafetyRecoveryCorrelation.fromProjectionGeneration(
        UUID.fromString("6b748be1-3000-4b54-b349-31fd777b2401"))
    private fun observation(state: SafetyRecoveryProjectionState, generation: SafetyRecoveryCorrelation? = null) =
        SafetyRecoveryRefreshObservation.fromProjection(state, generation)

    private fun fresh(holder: SafetyRecoveryRefreshHolder, state: SafetyRecoveryProjectionState,
                      generation: SafetyRecoveryCorrelation? = null) {
        val ticket = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(ticket, observation(state, generation)))
    }

    private fun expect(case: String, expected: SafetyRecoveryProjectionState, holder: SafetyRecoveryRefreshHolder) {
        println("SAFETY_DEADLINE_OBSERVED $case state=${holder.state()} syntheticOnly=true")
        assertEquals("SAFETY_DEADLINE_UNAVAILABLE $case", expected, holder.state())
    }

    @Test fun activeExpiryWarnsWithoutReleasingTicketOrStartingQueuedIo() {
        val holder = SafetyRecoveryRefreshHolder()
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertNull(holder.requestRefresh())
        assertNull(holder.requestRefresh())
        expect("activeExpiry", ambiguous, holder)
        val next = requireNotNull(holder.complete(active, observation(neutral)))
        assertNotSame(active, next)
        assertEquals(ambiguous, holder.state())
        assertNull(holder.complete(next, observation(neutral)))
        assertEquals(neutral, holder.state())
    }

    @Test fun lateNeutralCannotReplaceTimeoutWarning() {
        val holder = SafetyRecoveryRefreshHolder()
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertNull(holder.complete(active, observation(neutral)))
        expect("lateNeutral", ambiguous, holder)
    }

    @Test fun lateResolvedCannotReplaceWarningWhileQueuedFreshReadOwed() {
        val holder = SafetyRecoveryRefreshHolder()
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertNull(holder.requestRefresh())
        val next = requireNotNull(holder.complete(active, observation(resolved, gen)))
        expect("lateResolvedQueued", ambiguous, holder)
        assertNull(holder.complete(next, observation(resolved, gen)))
        assertEquals(resolved, holder.state())
    }

    @Test fun latePendingStrengthensWarningAndRequiresMatchingResolution() {
        val holder = SafetyRecoveryRefreshHolder()
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertNull(holder.complete(active, observation(pending, gen)))
        assertEquals(pending, holder.state())
        fresh(holder, neutral)
        assertEquals(ambiguous, holder.state())
        fresh(holder, resolved, gen)
        assertEquals(resolved, holder.state())
        println("SAFETY_DEADLINE_CONTROL latePending")
    }

    @Test fun knownPendingSurvivesExpiryAndLateMatchingResolved() {
        val holder = SafetyRecoveryRefreshHolder()
        fresh(holder, pending, gen)
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertEquals(pending, holder.state())
        assertNull(holder.complete(active, observation(resolved, gen)))
        expect("knownPending", pending, holder)
        fresh(holder, resolved, gen)
        assertEquals(resolved, holder.state())
    }

    @Test fun staleForeignAndDuplicateExpiryCannotChangeCurrentOrCompletedState() {
        val holder = SafetyRecoveryRefreshHolder()
        val foreign = requireNotNull(SafetyRecoveryRefreshHolder().requestRefresh())
        val old = requireNotNull(holder.requestRefresh())
        assertNull(holder.complete(old, observation(neutral)))
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(old)
        holder.expirePresentation(foreign)
        assertEquals(checking, holder.state())
        assertNull(holder.complete(active, observation(neutral)))
        holder.expirePresentation(active)
        holder.expirePresentation(active)
        assertEquals(neutral, holder.state())
        println("SAFETY_DEADLINE_CONTROL staleForeign")
    }

    @Test fun freshIndependentNeutralCanReplaceOnlyTimeoutUncertainty() {
        val holder = SafetyRecoveryRefreshHolder()
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        holder.expirePresentation(active)
        assertNull(holder.complete(active, observation(neutral)))
        expect("freshNeutral", ambiguous, holder)
        val next = requireNotNull(holder.requestRefresh())
        assertEquals(ambiguous, holder.state())
        assertNull(holder.complete(next, observation(neutral)))
        assertEquals(neutral, holder.state())
        assertEquals(checking, SafetyRecoveryRefreshHolder().state())
    }

    @Test fun actualModelAmbiguityRemainsStickyAfterExpiryAndFreshNeutral() {
        val holder = SafetyRecoveryRefreshHolder()
        fresh(holder, ambiguous)
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertEquals(ambiguous, holder.state())
        assertNull(holder.complete(active, observation(neutral)))
        fresh(holder, neutral)
        assertEquals(ambiguous, holder.state())
        println("SAFETY_DEADLINE_CONTROL observedAmbiguous")
    }

    @Test fun priorResolvedEvidenceDisappearanceCannotBecomeNeutralAfterExpiry() {
        val holder = SafetyRecoveryRefreshHolder()
        fresh(holder, resolved, gen)
        val active = requireNotNull(holder.requestRefresh())
        holder.expirePresentation(active)
        assertNull(holder.complete(active, observation(neutral)))
        fresh(holder, neutral)
        assertEquals(ambiguous, holder.state())
        println("SAFETY_DEADLINE_CONTROL vanishedResolved")
    }
}
