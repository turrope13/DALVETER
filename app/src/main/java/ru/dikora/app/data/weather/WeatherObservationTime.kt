package ru.dikora.app.data.weather

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A new wall-clock minute must identify exactly one instant. Reselecting an already
 * stored minute keeps its original offset and precision, including a repeated hour. */
internal fun resolveWeatherObservationTime(previous: Long, selected: LocalDateTime, zone: ZoneId): Long? {
    val originalMinute = Instant.ofEpochMilli(previous).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)
    if (originalMinute == selected) return previous
    val offset = zone.rules.getValidOffsets(selected).singleOrNull() ?: return null
    val instant = selected.toInstant(offset)
    if (instant < Instant.ofEpochMilli(Long.MIN_VALUE) || instant > Instant.ofEpochMilli(Long.MAX_VALUE)) return null
    return instant.toEpochMilli()
}
