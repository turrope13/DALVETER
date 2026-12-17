package ru.dikora.app.data.journal

import java.math.BigInteger

data class JournalDurationSummary(val validCount: Int, val invalidCount: Int, val totalMillis: Long?, val averageMillis: Long?, val longestMillis: Long?)

/** Wall-clock elapsed time only; pauses are not subtracted. Reject invalid or overflowing intervals. */
fun journalDurationSummary(outings: List<OutingEntity>): JournalDurationSummary =
    summarizeJournalDurations(outings)

internal fun summarizeJournalDurations(outings: List<OutingEntity>, onWideAddition: () -> Unit = {}): JournalDurationSummary {
    val completed = unambiguousJournalOutings(outings).filter { it.status == OutingStatus.COMPLETED }
    val durations = completed.mapNotNull { outing ->
        val end = outing.completedAt ?: return@mapNotNull null
        runCatching { Math.subtractExact(end, outing.startedAt) }.getOrNull()?.takeIf { it >= 0 }
    }
    val total = durations.fold(BigInteger.ZERO) { sum, value -> onWideAddition(); sum.add(BigInteger.valueOf(value)) }
    return JournalDurationSummary(durations.size, completed.size - durations.size,
        total.takeIf { durations.isNotEmpty() && it <= BigInteger.valueOf(Long.MAX_VALUE) }?.toLong(),
        if (durations.isEmpty()) null else total.divide(BigInteger.valueOf(durations.size.toLong())).toLong(), durations.maxOrNull())
}
