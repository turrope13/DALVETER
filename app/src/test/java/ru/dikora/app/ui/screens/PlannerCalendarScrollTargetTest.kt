package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PlannerCalendarScrollTargetTest {
    @Test fun rightmostSundayAndNextMonthMondayKeepWholeCellsVisible() {
        // 364 px content: 52 px per column; 268 px viewport at 320 dp with gutters.
        assertEquals(96, plannerCalendarScrollTarget(6, 364, 268, 0, 96))
        assertEquals(0, plannerCalendarScrollTarget(0, 364, 268, 96, 96))
    }

    @Test fun alreadyVisibleDayDoesNotMoveTheGridAndRoundingCannotOverrun() {
        assertEquals(20, plannerCalendarScrollTarget(3, 364, 268, 20, 96))
        assertEquals(97, plannerCalendarScrollTarget(6, 365, 268, 20, 97))
        assertEquals(0, plannerCalendarScrollTarget(6, 364, 364, 0, 0))
    }
}
