package ru.dikora.app.data.planner

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlannerLocalStartTimeTest {
    private val moscow = ZoneId.of("Europe/Moscow")

    @Test fun nonexistentLocalTimeIsNotSilentlyShiftedForward() {
        val transitionDate = LocalDate.of(2010, 3, 28)
        val gap = LocalTime.of(2, 30)
        val previous = Instant.parse("2010-03-28T00:45:00Z").toEpochMilli()

        assertEquals(0, moscow.rules.getValidOffsets(LocalDateTime.of(transitionDate, gap)).size)
        assertNull(resolvePlannerLocalStart(transitionDate, gap, moscow, previous))
    }

    @Test fun repeatedLocalTimeKeepsLaterOccurrenceWhenReconfirmed() {
        val transitionDate = LocalDate.of(2010, 10, 31)
        val repeatedTime = LocalTime.of(2, 30)
        val choice = LocalDateTime.of(transitionDate, repeatedTime)
        val offsets = moscow.rules.getValidOffsets(choice)
        assertEquals(2, offsets.size)
        val prior = choice.toInstant(offsets.last()).toEpochMilli()

        assertEquals(prior, resolvePlannerLocalStart(transitionDate, repeatedTime, moscow, prior))
    }

    @Test fun utcPickerDateIsRetainedWithTheExplicitDisplayZone() {
        val selected = Instant.parse("2026-12-17T00:00:00Z").toEpochMilli()
        val zone = ZoneOffset.ofHours(-8)
        val day = plannerPickedCalendarDate(selected)
        assertEquals(LocalDate.of(2026, 12, 17), day)
        assertEquals(Instant.parse("2026-12-17T10:15:00Z").toEpochMilli(),
            resolvePlannerLocalStart(day, LocalTime.of(2, 15), zone, selected))
    }
}
