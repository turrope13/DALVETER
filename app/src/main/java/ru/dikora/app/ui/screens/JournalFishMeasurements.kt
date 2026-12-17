package ru.dikora.app.ui.screens

import ru.dikora.app.data.journal.JournalEventEntity

internal data class JournalFishMeasurements(
    val count: Int?,
    val weight: Double?,
    val length: Double?,
    val invalidCount: Boolean = false,
    val invalidWeight: Boolean = false,
    val invalidLength: Boolean = false
) {
    val isValid: Boolean get() = !invalidCount && !invalidWeight && !invalidLength
}

internal fun journalFishCountInput(input: String): String = input.filter(Char::isDigit)
internal fun journalFishMetricInput(input: String): String = input.filter { it.isDigit() || it == '.' || it == ',' }

internal fun parseJournalFishMeasurements(count: String, weight: String, length: String, original: JournalEventEntity?): JournalFishMeasurements =
    JournalFishMeasurements(count.toIntOrNull(), weight.replace(',', '.').toDoubleOrNull(), length.replace(',', '.').toDoubleOrNull())
