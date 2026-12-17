package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.ui.screens.journalFishCountInput
import ru.dikora.app.ui.screens.journalFishMetricInput
import ru.dikora.app.ui.screens.parseJournalFishMeasurements

class JournalFishMeasurementEditorTest {
    @Test fun malformedCountCannotBecomeAnotherCatch() {
        listOf("1,5", "1.5", "-2", "2 шт.", "2147483648").forEach { raw ->
            val result = parseJournalFishMeasurements(journalFishCountInput(raw), "", "", null)
            assertTrue("$raw reached submit as ${result.count}", result.invalidCount)
            assertNull(result.count)
            assertFalse(result.isValid)
        }
    }

    @Test fun signedOrBrokenMeasurementsCannotBecomePositiveOrMissing() {
        listOf("−2,5", "-2.5", "1,2.3", "10 кг", "9".repeat(400), "NaN").forEach { raw ->
            val input = journalFishMetricInput(raw)
            val result = parseJournalFishMeasurements("", input, input, null)
            assertTrue("$raw reached submit as ${result.weight}", result.invalidWeight)
            assertTrue(result.invalidLength)
            assertNull(result.weight)
            assertNull(result.length)
            assertFalse(result.isValid)
        }
    }

    @Test fun preservesZeroMaxCountDecimalCommaDotAndOptionalBlank() {
        val result = parseJournalFishMeasurements(journalFishCountInput("2147483647"), journalFishMetricInput("2,5"), journalFishMetricInput("40.25"), null)
        assertTrue(result.isValid)
        assertEquals(Int.MAX_VALUE, result.count)
        assertEquals(2.5, result.weight)
        assertEquals(40.25, result.length)
        val zeros = parseJournalFishMeasurements("0", "0", "", null)
        assertTrue(zeros.isValid)
        assertEquals(0, zeros.count)
        assertEquals(0.0, zeros.weight)
        assertNull(zeros.length)
    }

    @Test fun unchangedStoredPrecisionCanBeSavedWithoutReformatting() {
        val original = JournalEventEntity(
            id = "synthetic-event", outingId = "synthetic-outing", type = JournalEventType.FISHING_RESULT,
            title = "", occurredAt = 10L, fishWeight = 1e-11, fishLength = 1e100
        )
        val result = parseJournalFishMeasurements("", original.fishWeight.toString(), original.fishLength.toString(), original)
        assertTrue(result.isValid)
        assertEquals(original.fishWeight, result.weight)
        assertEquals(original.fishLength, result.length)
    }
}
