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
    fun row(id: String, utc: String, kind: OutingKind = OutingKind.FISHING) =
        OutingEntity(id = id, kind = kind, title = id,
            startedAt = java.time.Instant.parse(utc).toEpochMilli(), updatedAt = 1L)
    val zone = java.time.ZoneId.of("Europe/Moscow")
    test("production source uses Moscow year boundary and global identity resolution") {
        val first = row("first", "2024-12-01T00:00:00Z")
        val previous = row("previous", "2024-12-31T22:30:00Z")
        val current = row("current", "2025-12-31T22:30:00Z")
        val conflict = row("conflict", "2026-01-03T00:00:00Z")
        val rows = listOf(first, previous, current, current, conflict,
            conflict.copy(kind = OutingKind.REST))
        val date = LocalDate.parse("2026-03-01")
        val source = journalActivitySource(rows, OutingKind.FISHING, date, zone)
        val stats = calculateJournalStatistics(rows, emptyList(), zone)
        check(source.firstRecordedMonth == ym(2024,12))
        check(source.counts == stats.outingsByMonth)
        val x = compare(source.counts, source.firstRecordedMonth, 2026,
            JournalActivityPeriod.WINTER, date.toString())
        check(x.recordedOutings == 1L && x.previousRecordedOutings == 2L)
        check(x.months[1].recorded == 1 && x.difference == -1L)
    }
    test("other kinds establish local history but do not inflate selected counts") {
        val rows = listOf(row("rest", "2024-01-01T00:00:00Z", OutingKind.REST),
            row("fish", "2025-08-01T00:00:00Z"))
        val date = LocalDate.parse("2025-09-01")
        val source = journalActivitySource(rows, OutingKind.FISHING, date, zone)
        check(source.firstRecordedMonth == ym(2024,1))
        check(source.counts == mapOf(ym(2025,8) to 1))
        val x = compare(source.counts, source.firstRecordedMonth, 2025,
            JournalActivityPeriod.SUMMER, date.toString())
        check(x.previousRecordedOutings == 0L && x.difference == 1L)
    }
    test("current future and ambiguous records never establish historical coverage") {
        val conflict = row("conflict", "2020-01-01T00:00:00Z")
        val rows = listOf(conflict, conflict.copy(title = "Other"),
            row("current", "2026-03-01T00:00:00Z"),
            row("future", "2027-01-01T00:00:00Z"),
            row("", "2019-01-01T00:00:00Z"))
        val source = journalActivitySource(rows, null, LocalDate.parse("2026-03-15"), zone)
        check(source.firstRecordedMonth == null && source.counts.isEmpty())
    }
    test("same instant respects selected calendar zone") {
        val rows = listOf(row("border", "2025-12-31T22:30:00Z"))
        val date = LocalDate.parse("2026-02-01")
        val moscow = journalActivitySource(rows, null, date, zone)
        val utc = journalActivitySource(rows, null, date, java.time.ZoneId.of("UTC"))
        check(moscow.counts == mapOf(ym(2026,1) to 1))
        check(utc.counts == mapOf(ym(2025,12) to 1))
    }
    println("Journal activity comparison: $passed scenarios passed")
}
