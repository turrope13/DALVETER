package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*

class PlannerDraftScopeTest {
    @Test fun currentPlanCanRecoverDraftAndOriginalRevision() {
        val original = plannerDraftScopeKey("plan-a", "creation-one")
        val afterRefresh = plannerDraftScopeKey("plan-a", "creation-two")
        val oldRevision = plannerDraftStateEnvelope(original, 100L)
        val draft = plannerDraftStateEnvelope(original, "Несохранённые заметки")
        assertTrue(plannerDraftStateMatches(afterRefresh, draft))
        assertTrue(plannerDraftStateMatches(afterRefresh, oldRevision))
        assertEquals(100L, oldRevision[1])
        assertEquals("Несохранённые заметки", draft[1])
    }

    @Test fun crossPlanDraftAndRevisionCannotBeRestoredTogetherOrIndividually() {
        val a = plannerDraftScopeKey("plan-a", "new-attempt")
        val b = plannerDraftScopeKey("plan-b", "new-attempt")
        assertFalse(plannerDraftStateMatches(b, plannerDraftStateEnvelope(a, "private draft")))
        assertFalse(plannerDraftStateMatches(b, plannerDraftStateEnvelope(a, 101L)))
    }

    @Test fun newDraftRequiresSameAttemptAndCannotFlowAcrossModes() {
        val a = plannerDraftScopeKey(null, "attempt-one")
        val b = plannerDraftScopeKey(null, "attempt-two")
        val edit = plannerDraftScopeKey("attempt-one", "attempt-one")
        val clearedPlace = plannerDraftStateEnvelope(a, null)
        assertTrue(plannerDraftStateMatches(a, clearedPlace))
        assertFalse(plannerDraftStateMatches(b, clearedPlace))
        assertFalse(plannerDraftStateMatches(edit, clearedPlace))
        assertFalse(plannerDraftStateMatches(a, listOf(a)))
        assertFalse(plannerDraftStateMatches(a, listOf(a, null, "extra")))
    }
}
