package ru.dikora.app.data.safety

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyReminderTimesTest {
    private val plan = SafetyPlan(id = "a", title = "Выезд", type = SafetyTripType.FISHING, returnAt = 3_600_000L)

    @Test fun openWarningWindowStillArmsANearTermAlarmBeforeTheDeadline() {
        val far = safetyReminderTimes(plan, 1_000L)!!
        assertEquals(3_600_000L, far.dueAt)
        assertEquals(3_600_000L - SAFETY_WARNING_WINDOW_MILLIS, far.warningAt)
        val inside = safetyReminderTimes(plan, 3_500_000L)!!
        assertEquals(3_600_000L, inside.dueAt)
        assertEquals(3_501_000L, inside.warningAt)
        assertTrue(inside.warningAt!! < inside.dueAt)
        val tooClose = safetyReminderTimes(plan, 3_599_500L)!!
        assertEquals(3_600_500L, tooClose.dueAt)
        assertNull(tooClose.warningAt)
        assertNull(safetyReminderTimes(plan.copy(status = SafetyPlanStatus.RETURNED), 1_000L))
        assertNull(safetyReminderTimes(plan.copy(id = ""), 1_000L))
        assertNull(safetyReminderTimes(plan.copy(returnAt = 0L), 1_000L))
    }

    @Test fun pastDeadlineStillRequestsANearTermDueAlarm() {
        val times = safetyReminderTimes(plan, 4_000_000L)!!
        assertTrue(times.dueAt > 4_000_000L)
        assertNull(times.warningAt)
    }

    @Test fun fieldNoticeDoesNotClaimAnEmergency() {
        assertNull(safetyFieldDeadlineNotice(plan, 1_000L))
        assertTrue(safetyFieldDeadlineNotice(plan, 3_500_000L)!!.contains("мин"))
        assertTrue(safetyFieldDeadlineNotice(plan, 4_000_000L)!!.contains("локальная отметка"))
        assertEquals("Контрольное время не задано.", safetyFieldDeadlineNotice(plan.copy(returnAt = null), 1_000L))
        assertNull(safetyFieldDeadlineNotice(plan.copy(status = SafetyPlanStatus.RETURNED), 4_000_000L))
    }
}
