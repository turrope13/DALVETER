package ru.dikora.app.data.journal

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class JournalStatisticsTest {
    private val outing = OutingEntity(id = "a", kind = OutingKind.FISHING, title = "Озёра   севера", startedAt = 0L)
    private fun result(id: String, count: Int?, species: String = "Окунь", outingId: String = "a") =
        JournalEventEntity(id = id, outingId = outingId, type = JournalEventType.FISHING_RESULT,
            title = "Улов", fishSpecies = species, fishCount = count)

    @Test
    fun countsOnlySelectedUniqueFishingResults() {
        val first = result("1", 3)
        val stats = calculateJournalStatistics(listOf(outing, outing), listOf(
            first, first, result("2", 2, " окунь "), result("3", 99, outingId = "other"),
            result("4", null), result("5", -1)
        ), ZoneId.of("UTC"))
        assertEquals(1, stats.totalOutings)
        assertEquals(5L, stats.recordedFishCount)
        assertEquals(2, stats.fishingResultsWithoutValidCount)
        assertEquals(1, stats.species.size)
        assertEquals(4, stats.species.single().resultEntries)
    }

    @Test
    fun wrongOutingKindDoesNotContributeToCatchTotals() {
        val rest = outing.copy(id = "b", kind = OutingKind.REST)
        val stats = calculateJournalStatistics(listOf(outing, rest), listOf(
            result("1", 3), result("2", 99, outingId = "b")
        ), ZoneId.of("UTC"))
        assertEquals(2, stats.totalOutings)
        assertEquals(3L, stats.recordedFishCount)
        assertEquals(1, stats.excludedFishingResults)
        assertEquals(3L, stats.species.single().recordedCount)
    }

    @Test
    fun conflictingIdAcrossOutingKindsCannotCountAsCatch() {
        val rest = outing.copy(id = "b", kind = OutingKind.REST)
        val stats = calculateJournalStatistics(listOf(outing, rest), listOf(
            result("1", 3), result("1", 99, outingId = "b")
        ), ZoneId.of("UTC"))
        assertEquals(0L, stats.recordedFishCount)
        assertTrue(stats.species.isEmpty())
    }

    @Test
    fun emptySelectionDoesNotInventResults() {
        val stats = calculateJournalStatistics(emptyList(), listOf(result("1", 3)), ZoneId.of("UTC"))
        assertEquals(0L, stats.recordedFishCount)
        assertTrue(stats.species.isEmpty())
    }

    @Test
    fun comparisonUsesRealStatisticsWithDeduplicationAndLocalYearBoundary() {
        val zone = ZoneId.of("Europe/Moscow")
        fun row(id: String, utc: String) = outing.copy(id = id, startedAt = java.time.Instant.parse(utc).toEpochMilli())
        val first = row("first", "2024-12-01T00:00:00Z")
        val previous = row("previous", "2024-12-31T22:30:00Z")
        val current = row("current", "2025-12-31T22:30:00Z")
        val conflict = row("conflict", "2026-01-03T00:00:00Z")
        val rows = listOf(first, previous, current, current, conflict, conflict.copy(title = "Conflict"))
        val stats = calculateJournalStatistics(rows, emptyList(), zone)
        val result = compareJournalActivity(stats.outingsByMonth, java.time.YearMonth.of(2024, 12), 2026,
            JournalActivityPeriod.WINTER, java.time.LocalDate.of(2026, 3, 1))
        assertEquals(1L, result.recordedOutings)
        assertEquals(2L, result.previousRecordedOutings)
        assertEquals(-1L, result.difference)
        assertEquals(java.time.YearMonth.of(2026, 1), result.months[1].month)
        assertEquals(1, result.months[1].recorded)
    }

    @Test
    fun searchNormalizesYoAndRepeatedSpaces() {
        assertTrue(matchesJournalOutingSearch(outing, "  ОЗЕРА севера "))
        assertFalse(matchesJournalOutingSearch(outing, "море"))
    }
}
