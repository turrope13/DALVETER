package ru.dikora.app.data.journal

import org.junit.Assert.*
import org.junit.Test

class FishingAnalyticsTest {
    private fun outing(id: String, kind: OutingKind = OutingKind.FISHING, status: OutingStatus = OutingStatus.COMPLETED) =
        OutingEntity(id = id, kind = kind, title = id, startedAt = 1L, status = status)
    private fun result(id: String, outing: String, count: Int?, lure: String = "Воблер") =
        JournalEventEntity(id = id, outingId = outing, type = JournalEventType.FISHING_RESULT,
            title = id, fishCount = count, lure = lure)

    @Test
    fun unknownResultsAreNotZeroCatch() {
        val report = calculateFishingAnalytics(
            listOf(outing("a"), outing("b"), outing("c"), outing("d"), outing("e")),
            listOf(result("1", "a", 3), result("2", "b", 0), result("3", "c", null),
                result("4", "e", 0), result("5", "e", null))
        )
        assertEquals(5, report.completedOutings)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(1, report.outingsWithExplicitZeroCatch)
        assertEquals(3, report.outingsWithUnknownResult)
    }

    @Test
    fun conflictingIdInOtherOutingPreventsFalseZeroCatch() {
        val report = calculateFishingAnalytics(listOf(outing("a"), outing("b", OutingKind.REST)),
            listOf(result("same", "a", 0), result("same", "b", 9)))
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(1, report.outingsWithUnknownResult)
        assertTrue(report.lures.isEmpty())
    }

    @Test
    fun lureStatisticsExcludeUnfinishedAndNonFishingOutings() {
        val first = result("1", "a", 3, "Воблер  красный")
        val report = calculateFishingAnalytics(
            listOf(outing("a"), outing("b"), outing("c", OutingKind.HUNTING),
                outing("d", status = OutingStatus.ACTIVE)),
            listOf(first, first, result("2", "b", 2, " воблер красный "),
                result("3", "c", 99), result("4", "d", 99), result("5", "a", -1))
        )
        val lure = report.lures.single()
        assertEquals(5L, lure.recordedFish)
        assertEquals(2, lure.outingCount)
        assertEquals(2, lure.resultEntries)
    }

    @Test
    fun weightOnlyCatchIsRecordedWithoutInventingAFishCount() {
        val outings = listOf(outing("weight-only"))
        val events = listOf(result("catch", "weight-only", null).copy(fishWeight = 1.25))

        val report = calculateFishingAnalytics(outings, events)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(0, report.outingsWithUnknownResult)
        assertTrue(report.lures.isEmpty())
        assertEquals(1, report.luresWithoutKnownCount)
        assertNull(calculateJournalStatistics(outings, events, java.time.ZoneId.of("Asia/Anadyr"))
            .recordedFishCountOrNull)
    }

    @Test
    fun positiveWeightInTheSameOutingRulesOutZeroAndDuplicateRowsDoNotMultiplyOutings() {
        val weighed = result("weight", "mixed", null).copy(fishWeight = 0.25)
        val report = calculateFishingAnalytics(
            listOf(outing("mixed"), outing("true-zero")),
            listOf(result("quantity", "mixed", 0), weighed, weighed,
                result("zero", "true-zero", 0).copy(fishWeight = 0.0))
        )
        assertEquals(2, report.completedOutings)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(1, report.outingsWithExplicitZeroCatch)
        assertEquals(0, report.outingsWithUnknownResult)
    }

    @Test
    fun missingZeroInvalidOrAmbiguousWeightsAreNotPositiveEvidence() {
        val weights = listOf(null, 0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY)
        val outings = weights.indices.map { outing("fixture-$it") } + outing("conflict")
        val events = weights.mapIndexed { index, weight ->
            result("weight-$index", "fixture-$index", null).copy(fishWeight = weight)
        } + listOf(
            result("ambiguous", "conflict", null).copy(fishWeight = 1.0),
            result("ambiguous", "conflict", null).copy(fishWeight = 2.0),
        )

        val report = calculateFishingAnalytics(outings, events)
        assertEquals(0, report.outingsWithRecordedCatch)
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(outings.size, report.outingsWithUnknownResult)
    }

}
