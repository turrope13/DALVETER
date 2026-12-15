package ru.dikora.app.data.journal

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Input from the already identity-checked, period-filtered outing selection. */
data class JournalCalendarEntry(val startedAt: Long, val completed: Boolean)

enum class JournalStartPeriod(val label: String) {
    NIGHT("00:00–05:59"), MORNING("06:00–11:59"), AFTERNOON("12:00–17:59"), EVENING("18:00–23:59")
}

data class JournalCalendarBucket(val outings: Int, val completed: Int)

data class JournalCalendarAnalytics(
    val byWeekday: Map<DayOfWeek, JournalCalendarBucket>,
    val byStartPeriod: Map<JournalStartPeriod, JournalCalendarBucket>,
    val totalOutings: Int,
    val activeDates: Int,
    val excludedFutureDates: Int
)

/** Calendar dates and start times in the selected zone, not time spent outside or a forecast. */
fun journalCalendarAnalytics(entries: List<JournalCalendarEntry>, today: LocalDate, zone: ZoneId): JournalCalendarAnalytics {
    val weekday = IntArray(7)
    val weekdayDone = IntArray(7)
    val periods = IntArray(4)
    val periodsDone = IntArray(4)
    val dates = hashSetOf<LocalDate>()
    var future = 0
    var total = 0
    for (entry in entries) {
        val local = Instant.ofEpochMilli(entry.startedAt).atZone(zone)
        val date = local.toLocalDate()
        if (date > today) { future++; continue }
        dates.add(date)
        val day = local.dayOfWeek.value - 1
        val period = local.hour / 6
        weekday[day]++
        periods[period]++
        if (entry.completed) { weekdayDone[day]++; periodsDone[period]++ }
        total++
    }
    return JournalCalendarAnalytics(
        DayOfWeek.entries.associateWith { JournalCalendarBucket(weekday[it.ordinal], weekdayDone[it.ordinal]) },
        JournalStartPeriod.entries.associateWith { JournalCalendarBucket(periods[it.ordinal], periodsDone[it.ordinal]) },
        total, dates.size, future
    )
}
