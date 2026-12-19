package ru.dikora.app.data.safety

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyDeadlineClockLabelTest {
    @Test fun repeatedLocalHourKeepsAnOffsetWithoutRewritingTheInstant() {
        val zone = ZoneId.of("Europe/Warsaw")
        val overlapLocal = LocalDateTime.of(2026, 10, 25, 2, 30)
        val overlap = overlapLocal.atZone(zone).withEarlierOffsetAtOverlap().toInstant().toEpochMilli()
        assertTrue(zone.rules.getValidOffsets(overlapLocal).size > 1)
        val label = formatSafetyDate(overlap, zone)
        assertTrue(label.contains("UTC"))
        val ordinary = LocalDateTime.of(2026, 6, 21, 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertFalse(formatSafetyDate(ordinary, zone).contains("UTC"))
    }
}
