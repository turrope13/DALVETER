package ru.dikora.app.ui.screens

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal const val HOUR_MS = 3_600_000L

internal fun slotCenter(index: Int, count: Int) = (index + .5f) / count

internal fun horizons(times: List<Long>): List<Int> {
    if (times.isEmpty()) return emptyList()
    val available = ((times.last() - times.first()) / HOUR_MS + 1).coerceIn(1, 72).toInt()
    return (listOf(24, 48).filter { it < available } + available)
}

internal fun inHorizon(time: Long, start: Long, hours: Int) =
    time - start in 0 until hours * HOUR_MS

internal fun joinSamples(indexDelta: Int, elapsed: Long) =
    indexDelta == 1 && elapsed in 1..HOUR_MS

internal fun fullDay(times: List<Long>, day: LocalDate, zone: ZoneId): Boolean {
    val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val covered = times.map { (it - start) / HOUR_MS }.toSet()
    return times.all { it in start until end } && covered.size * HOUR_MS == end - start
}

internal fun weatherNumber(value: Double): String =
    String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.').replace('.', ',')
        .let { if (it == "-0") "0" else it }
