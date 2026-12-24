package ru.dikora.app.data.journal

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.parseJournalFishMeasurements
import java.time.ZoneOffset

class FishingLengthEvidenceTest {
    private fun outing(id: String, kind: OutingKind = OutingKind.FISHING, status: OutingStatus = OutingStatus.COMPLETED) =
        OutingEntity(id = id, kind = kind, title = "Synthetic outing", startedAt = 1_760_000_000_000L,
            status = status, completedAt = if (status == OutingStatus.COMPLETED) 1_760_000_060_000L else null,
            openSlot = if (status == OutingStatus.COMPLETED) null else "OPEN")
    private fun event(id: String, outing: String, count: Int? = null, length: Double? = null) =
        JournalEventEntity(id = id, outingId = outing, type = JournalEventType.FISHING_RESULT,
            title = "Synthetic fishing result", occurredAt = 1_760_000_001_000L,
            fishCount = count, fishLength = length, lure = "Приманка")

    @Test fun lengthOnlyAcceptedByRealEditorShowsRecordedCatchWithoutInventingCount() {
        val input = parseJournalFishMeasurements("", "", "35,5", null)
        assertTrue(input.isValid)
        assertNull(input.count)
        assertNull(input.weight)
        assertEquals(35.5, requireNotNull(input.length), 0.0)
        val rows = listOf(outing("measurement"))
        val events = listOf(event("length-only", "measurement", input.count, input.length))
        val report = calculateFishingAnalytics(rows, events)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(0, report.outingsWithUnknownResult)
        assertTrue(report.lures.isEmpty())
        assertEquals(1, report.luresWithoutKnownCount)
        val counts = calculateJournalStatistics(rows, events, ZoneOffset.UTC)
        assertNull(counts.recordedFishCountOrNull)
        assertTrue(counts.catchPartial)
        assertEquals(0, counts.validFishingCountEntries)
    }

    @Test fun positiveLengthRulesOutFalseExplicitZeroEvenWhenRecordedQuantityIsZero() {
        val input = parseJournalFishMeasurements("0", "", "28", null)
        assertTrue(input.isValid)
        val rows = listOf(outing("measurement"))
        val events = listOf(event("length-with-zero", "measurement", input.count, input.length))
        val report = calculateFishingAnalytics(rows, events)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(0, report.outingsWithUnknownResult)
        // Analytics must not change the explicitly stored quantity to an inferred one.
        assertEquals(0L, requireNotNull(calculateJournalStatistics(rows, events, ZoneOffset.UTC).recordedFishCountOrNull))
        assertEquals(0, events.single().fishCount)
    }

    @Test fun missingZeroNegativeAndNonfiniteLengthsAreNotCatchEvidence() {
        val lengths = listOf(null, 0.0, -0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)
        val rows = lengths.indices.map { outing("invalid-$it") }
        val events = lengths.mapIndexed { i, length -> event("length-$i", "invalid-$i", length = length) }
        val report = calculateFishingAnalytics(rows, events)
        assertEquals(0, report.outingsWithRecordedCatch)
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(rows.size, report.outingsWithUnknownResult)
    }

    @Test fun lengthEvidenceStillRespectsGlobalIdentityAndCompletedFishingScope() {
        val good = event("positive", "complete", length = 20.0)
        val rows = listOf(outing("complete"), outing("ambiguous"), outing("zero"),
            outing("active", status = OutingStatus.ACTIVE), outing("rest", kind = OutingKind.REST))
        val events = listOf(good, good, event("conflict", "ambiguous", length = 25.0),
            event("conflict", "rest", length = 30.0), event("unfinished", "active", length = 40.0),
            event("wrong-kind", "rest", length = 50.0), event("zero-count", "zero", count = 0, length = 0.0))
        val report = calculateFishingAnalytics(rows, events)
        assertEquals(3, report.completedOutings)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(1, report.outingsWithExplicitZeroCatch)
        assertEquals(1, report.outingsWithUnknownResult)
    }
}
