package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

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

/** RED seam only; no UI callsite. */
internal fun weatherMoonCalendar(month: YearMonth, zone: ZoneId, now: Instant): WeatherMoonMonth? = null
