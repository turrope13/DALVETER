package ru.dikora.app.data.journal

import java.math.BigInteger

data class JournalDurationSummary(val validCount: Int, val invalidCount: Int, val totalMillis: Long?, val averageMillis: Long?, val longestMillis: Long?)

/** Wall-clock elapsed time only; pauses are not subtracted. Reject invalid or overflowing intervals. */
fun journalDurationSummary(outings: List<OutingEntity>): JournalDurationSummary =
    summarizeJournalDurations(outings)

internal fun summarizeJournalDurations(
    outings: List<OutingEntity>,
    onWideAddition: () -> Unit = {}
): JournalDurationSummary {
    var count = 0
    var invalid = 0
    var longest = 0L
    var narrowTotal = 0L
    var wideTotal: BigInteger? = null
    for (outing in unambiguousJournalOutings(outings)) {
        if (outing.status != OutingStatus.COMPLETED) continue
        val end = outing.completedAt
        val duration = if (end == null) null else try {
            Math.subtractExact(end, outing.startedAt)
        } catch (_: ArithmeticException) {
            null
        }
        if (duration == null || duration < 0L) {
            invalid++
            continue
        }
        count++
        longest = maxOf(longest, duration)
        val currentWide = wideTotal
        if (currentWide != null || duration > Long.MAX_VALUE - narrowTotal) {
            // Non-negative additions never bring an overflowing total back into range.
            onWideAddition()
            wideTotal = (currentWide ?: BigInteger.valueOf(narrowTotal)).add(BigInteger.valueOf(duration))
        } else {
            narrowTotal += duration
        }
    }
    if (count == 0) return JournalDurationSummary(0, invalid, null, null, null)
    val wide = wideTotal
    val average = wide?.divide(BigInteger.valueOf(count.toLong()))?.toLong() ?: narrowTotal / count
    return JournalDurationSummary(count, invalid, narrowTotal.takeIf { wide == null }, average, longest)
}
