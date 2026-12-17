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

// Keep pasted text intact: filtering punctuation here would change the reported measurement.
internal fun journalFishCountInput(input: String): String = input
internal fun journalFishMetricInput(input: String): String = input

private val journalFishDecimal = Regex("(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

internal fun parseJournalFishMeasurements(
    count: String, weight: String, length: String, original: JournalEventEntity?
): JournalFishMeasurements {
    val countValue = if (original != null && count == original.fishCount?.toString()) original.fishCount else
        count.trim().takeIf { it.all(Char::isDigit) }?.toIntOrNull()
    val weightValue = parseJournalFishDecimal(weight, original?.fishWeight)
    val lengthValue = parseJournalFishDecimal(length, original?.fishLength)
    return JournalFishMeasurements(
        count = countValue, weight = weightValue, length = lengthValue,
        invalidCount = count.isNotBlank() && countValue == null,
        invalidWeight = weight.isNotBlank() && weightValue == null,
        invalidLength = length.isNotBlank() && lengthValue == null
    )
}

private fun parseJournalFishDecimal(input: String, original: Double?): Double? {
    // Existing values can be rendered using a scientific exponent by Double.toString().
    if (original != null && input == original.toString()) return original
    return input.trim().takeIf(journalFishDecimal::matches)
        ?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite)
}
