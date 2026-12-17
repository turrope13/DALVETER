package ru.dikora.app.data.journal

import java.math.BigInteger
import kotlin.random.Random

private fun outing(id: String, start: Long, end: Long?, status: OutingStatus = OutingStatus.COMPLETED) =
    OutingEntity(id = id, kind = OutingKind.FISHING, title = "Synthetic", startedAt = start,
        completedAt = end, status = status, updatedAt = 1L, openSlot = null)

private fun reference(outings: List<OutingEntity>): JournalDurationSummary {
    val completed = outings.distinct().filter { it.id.isNotBlank() }.groupBy { it.id }
        .values.mapNotNull { it.singleOrNull() }.filter { it.status == OutingStatus.COMPLETED }
    val durations = completed.mapNotNull { row ->
        val end = row.completedAt ?: return@mapNotNull null
        val candidate = BigInteger.valueOf(end).subtract(BigInteger.valueOf(row.startedAt))
        candidate.takeIf { it.signum() >= 0 && it.bitLength() <= 63 }
    }
    val sum = durations.fold(BigInteger.ZERO, BigInteger::add)
    return JournalDurationSummary(durations.size, completed.size - durations.size,
        sum.takeIf { durations.isNotEmpty() && it.bitLength() <= 63 }?.toLong(),
        durations.takeIf { it.isNotEmpty() }?.let { sum.divide(BigInteger.valueOf(it.size.toLong())).toLong() },
        durations.maxOrNull()?.toLong())
}

fun main() {
    var passed = 0
    fun test(name: String, body: () -> Unit) { body(); passed++; println("PASS $name") }
    test("empty missing reversed arithmetic overflow and open rows") {
        val rows = listOf(outing("missing", 0L, null), outing("backward", 10L, 0L),
            outing("overflow", Long.MIN_VALUE, Long.MAX_VALUE), outing("open", 0L, null, OutingStatus.ACTIVE))
        check(journalDurationSummary(emptyList()) == JournalDurationSummary(0, 0, null, null, null))
        check(journalDurationSummary(rows) == JournalDurationSummary(0, 3, null, null, null))
    }
    test("zero duration exact limits mean and duplicate identity policies") {
        val exact = outing("limit", 0L, Long.MAX_VALUE)
        val zero = outing("zero", Long.MIN_VALUE, Long.MIN_VALUE)
        val conflicted = outing("conflict", -100L, 50L)
        val rows = listOf(exact, exact.copy(), zero, conflicted, conflicted.copy(completedAt = 100L), outing("", 0, 99))
        check(journalDurationSummary(rows) == JournalDurationSummary(2, 0, Long.MAX_VALUE, Long.MAX_VALUE / 2, Long.MAX_VALUE))
    }
    test("wide total keeps exact average and longest") {
        val bound = Long.MAX_VALUE
        val rows = listOf(outing("wide-1", 0L, bound), outing("wide-2", 0L, bound - 1), outing("wide-3", 0L, bound - 4))
        check(journalDurationSummary(rows) == JournalDurationSummary(3, 0, null, bound - 2, bound))
    }
    test("fixed seed histories match independent arbitrary-precision oracle") {
        val rng = Random(51991)
        val moments = listOf(Long.MIN_VALUE, Long.MIN_VALUE + 1L, -50L, 0L, 1L, 80L, Long.MAX_VALUE - 1, Long.MAX_VALUE, null)
        repeat(400) {
            val rows = List(48) {
                val start = moments.filterNotNull().random(rng)
                outing("id-${rng.nextInt(50)}", start, moments.random(rng), OutingStatus.entries.random(rng))
            }
            check(journalDurationSummary(rows) == reference(rows))
        }
    }
    test("ordinary saved history never needs wide additions") {
        val rows = List(10_000) { i -> outing("regular-$i", i * 86_400_000L, i * 86_400_000L + 3_600_000L + i) }
        var wide = 0
        check(summarizeJournalDurations(rows) { wide++ } == reference(rows))
        println("JOURNAL_DURATION rows=${rows.size} wide_additions=$wide")
        check(wide == 0) { "ordinary duration history used arbitrary precision per row" }
    }
    println("Journal duration: $passed scenarios passed")
}
