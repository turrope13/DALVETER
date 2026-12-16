package ru.dikora.app.data.journal

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private const val PERCENT_SCALE = 100.0
private const val MIN_COMPARISON_YEAR = 2
private const val MAX_COMPARISON_YEAR = 9998

/** Winter belongs to the year containing January and February. */
enum class JournalActivityPeriod(val label: String, val monthCount: Int, private val first: Int) {
    YEAR("Год", 12, 1),
    WINTER("Зима", 3, 12),
    SPRING("Весна", 3, 3),
    SUMMER("Лето", 3, 6),
    AUTUMN("Осень", 3, 9);

    internal fun firstMonth(year: Int): YearMonth =
        YearMonth.of(if (this == WINTER) year - 1 else year, first)

    fun labelFor(year: Int): String =
        if (this == WINTER) "$label ${year - 1}/$year" else "$label $year"
}

/** A null count means that the supplied local history does not cover that month. */
data class JournalActivityMonth(val month: YearMonth, val recorded: Int?, val previousRecorded: Int?) {
    val previousMonth: YearMonth get() = month.minusYears(1)
}

data class JournalActivityComparison(
    val year: Int,
    val period: JournalActivityPeriod,
    val months: List<JournalActivityMonth>
) {
    val isComplete: Boolean get() = months.size == period.monthCount
    val recordedOutings: Long? get() = total { it.recorded }
    val previousRecordedOutings: Long? get() = total { it.previousRecorded }
    val difference: Long? get() {
        val current = recordedOutings
        val previous = previousRecordedOutings
        return if (current != null && previous != null) current - previous else null
    }
    val changePercent: Double? get() {
        val previous = previousRecordedOutings
        val delta = difference
        return if (previous != null && previous != 0L && delta != null) {
            delta.toDouble() * PERCENT_SCALE / previous
        } else null
    }

    private fun total(count: (JournalActivityMonth) -> Int?): Long? =
        months.takeIf { it.isNotEmpty() && it.all { month -> count(month) != null } }
            ?.sumOf { requireNotNull(count(it)).toLong() }

    fun summaryRu(): String {
        if (months.isEmpty()) return "Нет завершённых месяцев для сравнения."
        val scope = "Завершённых месяцев: ${months.size} из ${period.monthCount}."
        val current = recordedOutings?.toString() ?: "недостаточно истории"
        val previous = previousRecordedOutings?.toString() ?: "недостаточно истории"
        val delta = difference ?: return "$scope Записано выездов: $current / $previous. Сравнение недоступно."
        val sign = if (delta > 0) "+$delta" else delta.toString()
        val percent = changePercent?.let { " (" + String.format(Locale.forLanguageTag("ru-RU"), "%.1f", it) + " %)" }.orEmpty()
        return "$scope Записано выездов: $current / $previous. Разница: $sign$percent."
    }
}

/**
 * Use counts from a complete, unpaginated local snapshot for the chosen kind.
 * firstRecordedMonth is the earliest month in that snapshot across all kinds,
 * not a claim that the user recorded every real outing. Before that month the
 * history is unavailable; within its span an empty bucket means zero saved rows.
 * Null coverage (empty or unavailable history) never invents a baseline.
 * Only matching completed calendar months participate; the current month is excluded.
 */
fun compareJournalActivity(
    outingsByMonth: Map<YearMonth, Int>,
    firstRecordedMonth: YearMonth?,
    year: Int,
    period: JournalActivityPeriod,
    today: LocalDate
): JournalActivityComparison {
    require(year in MIN_COMPARISON_YEAR..MAX_COMPARISON_YEAR) { "Недопустимый год сравнения." }
    require(outingsByMonth.values.all { it >= 0 })
    require(firstRecordedMonth != null || outingsByMonth.isEmpty())
    require(firstRecordedMonth == null || outingsByMonth.keys.all { it >= firstRecordedMonth })
    val currentMonth = YearMonth.from(today)
    fun count(month: YearMonth): Int? =
        if (firstRecordedMonth == null || month < firstRecordedMonth) null else outingsByMonth[month] ?: 0
    val months = (0 until period.monthCount).map { period.firstMonth(year).plusMonths(it.toLong()) }
        .takeWhile { it < currentMonth }
        .map { JournalActivityMonth(it, count(it), count(it.minusYears(1))) }
    return JournalActivityComparison(year, period, months)
}
