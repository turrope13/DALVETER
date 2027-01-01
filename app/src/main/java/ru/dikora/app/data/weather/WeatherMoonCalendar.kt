package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class WeatherMoonDay(
    val date: LocalDate,
    val phase: ApproxMoonPhase?,
    val illuminatedPercent: Int?,
    val today: Boolean,
)

internal data class WeatherMoonMonth(
    val month: YearMonth,
    val civilToday: LocalDate,
    val weeks: List<List<WeatherMoonDay?>>,
)

/** Local civil monthly calendar; approximate moon model only, no network or new source. */
internal fun weatherMoonCalendar(month: YearMonth, zone: ZoneId, now: Instant): WeatherMoonMonth? = runCatching {
    val today=now.atZone(zone).toLocalDate()
    require(ChronoUnit.MONTHS.between(YearMonth.from(today),month) in -12L..12L)
    val offset=month.atDay(1).dayOfWeek.value-1
    val slots=MutableList<WeatherMoonDay?>(offset) { null }
    for (number in 1..month.lengthOfMonth()) {
        val date=month.atDay(number)
        val sameDay=date==today
        val instant=if (sameDay) now else date.atTime(12,0).atZone(zone).toInstant()
        val illuminated=estimateMoonIlluminatedFraction(instant)
            ?.takeIf { it.isFinite() && it in 0.0..1.0 }?.let { (it*100.0).toInt() }
        slots+=WeatherMoonDay(date,estimateMoonPhase(instant),illuminated,sameDay)
    }
    while (slots.size%7!=0) slots+=null
    WeatherMoonMonth(month,today,slots.chunked(7))
}.getOrNull()
