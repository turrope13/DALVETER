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

// Keep an overflow marker so a truncated paste cannot become a valid measurement.
private const val MAX_FISH_INPUT = 350
internal fun journalFishCountInput(input: String): String = input.take(MAX_FISH_INPUT + 1)
internal fun journalFishMetricInput(input: String): String = input.take(MAX_FISH_INPUT + 1)

private val journalFishDecimal = Regex("(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

internal fun parseJournalFishMeasurements(
    count: String, weight: String, length: String, original: JournalEventEntity?
): JournalFishMeasurements {
    val countValue = when {
        count.length > MAX_FISH_INPUT -> null
        original != null && count == original.fishCount?.toString() -> original.fishCount
        else -> count.trim().takeIf { it.all(Char::isDigit) }?.toIntOrNull()
    }
    val weightValue = parseJournalFishDecimal(weight, original?.fishWeight)
    val lengthValue = parseJournalFishDecimal(length, original?.fishLength)
    return JournalFishMeasurements(
        count = countValue, weight = weightValue, length = lengthValue,
        invalidCount = invalidFishInput(count, countValue),
        invalidWeight = invalidFishInput(weight, weightValue),
        invalidLength = invalidFishInput(length, lengthValue)
    )
}

private fun invalidFishInput(input: String, parsed: Number?): Boolean =
    input.length > MAX_FISH_INPUT || (input.isNotBlank() && parsed == null)

private fun parseJournalFishDecimal(input: String, original: Double?): Double? {
    if (input.length > MAX_FISH_INPUT) return null
    // Existing values can be rendered using a scientific exponent by Double.toString().
    if (original != null && input == original.toString()) return original
    val text = input.trim().takeIf(journalFishDecimal::matches) ?: return null
    val value = text.replace(',', '.').toDoubleOrNull() ?: return null
    // A nonzero value that underflows is invalid, not a measured zero.
    return value.takeIf { it.isFinite() && (it != 0.0 || text.none { digit -> digit in '1'..'9' }) }
}
