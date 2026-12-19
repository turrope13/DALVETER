package ru.dikora.app.data.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalDurationSummaryTest {
    private fun outing(id: String, start: Long, end: Long?, status: OutingStatus = OutingStatus.COMPLETED) =
        OutingEntity(id = id, kind = OutingKind.FISHING, title = id, startedAt = start,
            status = status, completedAt = end, openSlot = if (status == OutingStatus.ACTIVE) "OPEN" else null)

    @Test fun openAndOverflowingIntervalsAreInvalidNotZero() {
        val ok = outing("a", 1_000L, 4_000L)
        val open = outing("b", 1_000L, null, OutingStatus.ACTIVE)
        val inverted = outing("c", 5_000L, 4_000L)
        val summary = journalDurationSummary(listOf(ok, open, inverted))
        assertEquals(1, summary.validCount)
        assertEquals(1, summary.invalidCount)
        assertEquals(3_000L, summary.totalMillis)
        assertEquals(3_000L, summary.averageMillis)
        assertEquals(3_000L, summary.longestMillis)
    }

    @Test fun wideTotalsKeepAverageWithoutALongSum() {
        val a = outing("a", 0L, Long.MAX_VALUE)
        val b = outing("b", 0L, Long.MAX_VALUE)
        val summary = journalDurationSummary(listOf(a, b))
        assertEquals(2, summary.validCount)
        assertNull(summary.totalMillis)
        assertEquals(Long.MAX_VALUE, summary.averageMillis)
        assertEquals(Long.MAX_VALUE, summary.longestMillis)
    }
}
