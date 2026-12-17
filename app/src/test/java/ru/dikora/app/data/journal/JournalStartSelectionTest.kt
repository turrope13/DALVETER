package ru.dikora.app.data.journal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalStartSelectionTest {
    private val overlap = Instant.parse("2014-10-25T22:30:17.123Z").toEpochMilli()
    private val moscow = ZoneId.of("Europe/Moscow")

    @Test fun unchangedMinutePreservesSecondsAndMillis() {
        val source = Instant.parse("2026-12-17T10:24:48.321Z").toEpochMilli()
        assertEquals(source, applyJournalStartMinute(source, 10, 24, ZoneOffset.UTC))
    }

    @Test fun unchangedDatePreservesTheSecondMoscowOverlapOccurrence() {
        assertEquals(ZoneOffset.ofHours(3), Instant.ofEpochMilli(overlap).atZone(moscow).offset)
        val date = LocalDate.of(2014, 10, 26)
        assertEquals(overlap, applyJournalStartDate(overlap, date, moscow))
    }

    @Test fun unchangedMinuteKeepsExactMoscowOverlapOccurrence() {
        assertEquals(overlap, applyJournalStartMinute(overlap, 1, 30, moscow))
    }

    @Test fun explicitlyChangedDateAndMinuteRetainExistingPrecisionRules() {
        val utc = ZoneOffset.UTC
        val source = Instant.parse("2026-12-17T10:24:48.321Z").toEpochMilli()
        assertEquals(Instant.parse("2026-12-18T10:24:48.321Z").toEpochMilli(),
            applyJournalStartDate(source, LocalDate.of(2026, 12, 18), utc))
        assertEquals(Instant.parse("2026-12-17T11:12:00Z").toEpochMilli(),
            applyJournalStartMinute(source, 11, 12, utc))
        // Explicit overlap edits still choose the existing earlier-offset rule in atZone.
        assertEquals(Instant.parse("2014-10-25T21:31:00Z").toEpochMilli(),
            applyJournalStartMinute(overlap, 1, 31, moscow))
    }
}
