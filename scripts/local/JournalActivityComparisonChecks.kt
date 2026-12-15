import ru.dikora.app.data.journal.*
import java.time.LocalDate
import java.time.YearMonth

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun ym(y: Int, m: Int) = YearMonth.of(y, m)
    fun compare(rows: Map<YearMonth, Int>, first: YearMonth?, year: Int, period: JournalActivityPeriod, today: String) =
        compareJournalActivity(rows, first, year, period, LocalDate.parse(today))
    test("winter crosses calendar year and compares matching months") {
        val counts = mapOf(ym(2024,12) to 2, ym(2025,1) to 1, ym(2025,2) to 1, ym(2025,12) to 3, ym(2026,1) to 2, ym(2026,2) to 1)
        val x = compare(counts, ym(2024,12), 2026, JournalActivityPeriod.WINTER, "2026-03-01")
        check(x.isComplete && x.recordedOutings == 6L && x.previousRecordedOutings == 4L && x.changePercent == 50.0)
        check(x.months.first().month == ym(2025,12) && x.months.last().previousMonth == ym(2025,2))
    }
    test("incomplete winter excludes January and February") {
        val x = compare(mapOf(ym(2024,12) to 2, ym(2025,12) to 3, ym(2026,1) to 100), ym(2024,12), 2026, JournalActivityPeriod.WINTER, "2026-01-15")
        check(!x.isComplete && x.months.size == 1 && x.difference == 1L)
    }
    test("unavailable earlier months never become a zero baseline") {
        val x = compare(mapOf(ym(2025,6) to 1), ym(2025,6), 2025, JournalActivityPeriod.SUMMER, "2025-09-01")
        check(x.recordedOutings == 1L && x.previousRecordedOutings == null && x.difference == null && x.changePercent == null)
        check("недостаточно истории" in x.summaryRu())
    }
    test("partial earlier coverage cannot yield total comparison") {
        val x = compare(mapOf(ym(2024,7) to 1), ym(2024,7), 2025, JournalActivityPeriod.SUMMER, "2025-09-01")
        check(x.recordedOutings == 0L && x.previousRecordedOutings == null && x.months.first().previousRecorded == null)
    }
    test("covered empty months are zero records not unknown") {
        val x = compare(mapOf(ym(2025,8) to 1), ym(2024,1), 2025, JournalActivityPeriod.SUMMER, "2025-09-01")
        check(x.previousRecordedOutings == 0L && x.difference == 1L && x.changePercent == null && '%' !in x.summaryRu())
    }
    test("both zero returns zero delta without percentage") {
        val x = compare(emptyMap(), ym(2023,1), 2025, JournalActivityPeriod.SPRING, "2025-06-01")
        check(x.recordedOutings == 0L && x.previousRecordedOutings == 0L && x.difference == 0L && x.changePercent == null)
    }
    test("future and current month excluded") {
        val x = compare(emptyMap(), ym(2023,1), 2026, JournalActivityPeriod.AUTUMN, "2026-09-20")
        check(x.months.isEmpty() && x.difference == null)
        val y = compare(emptyMap(), ym(2023,1), 2027, JournalActivityPeriod.YEAR, "2026-09-20")
        check(y.months.isEmpty())
    }
    test("current year matches only completed months") {
        val x = compare(mapOf(ym(2025,1) to 3, ym(2026,1) to 5, ym(2026,2) to 99), ym(2025,1), 2026, JournalActivityPeriod.YEAR, "2026-02-28")
        check(x.months.size == 1 && x.difference == 2L)
    }
    test("empty history cannot imply a zero baseline") {
        val x = compare(emptyMap(), null, 2025, JournalActivityPeriod.YEAR, "2026-01-01")
        check(x.isComplete && x.recordedOutings == null && x.previousRecordedOutings == null)
    }
    test("annual counts use Long and do not overflow Int") {
        val x = compare(mapOf(ym(2025,1) to Int.MAX_VALUE, ym(2025,2) to Int.MAX_VALUE), ym(2024,1), 2025, JournalActivityPeriod.YEAR, "2026-01-01")
        check(x.isComplete && x.recordedOutings == 4294967294L && x.difference == 4294967294L)
    }
    test("invalid coverage and negative counts rejected") {
        check(runCatching { compare(mapOf(ym(2025,1) to -1), ym(2024,1), 2025, JournalActivityPeriod.YEAR, "2026-01-01") }.isFailure)
        check(runCatching { compare(mapOf(ym(2025,1) to 1), null, 2025, JournalActivityPeriod.YEAR, "2026-01-01") }.isFailure)
        check(runCatching { compare(mapOf(ym(2025,1) to 1), ym(2025,2), 2025, JournalActivityPeriod.YEAR, "2026-01-01") }.isFailure)
    }
    println("Journal activity comparison: $passed scenarios passed")
}
