package ru.dikora.app.data.planner

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Material DatePicker encodes the chosen calendar date as a UTC midnight. */
internal fun plannerPickedCalendarDate(selectedUtcMillis: Long): LocalDate =
    Instant.ofEpochMilli(selectedUtcMillis).atOffset(ZoneOffset.UTC).toLocalDate()

/** Resolve an editor's calendar choice without silently moving it out of a clock gap.
 * If the wall time occurs twice, keep the existing offset when it is still valid there. */
internal fun resolvePlannerLocalStart(
    date: LocalDate, time: LocalTime, zone: ZoneId, previousStartsAt: Long
): Long? {
    val requested = LocalDateTime.of(date, time)
    return requested.atZone(zone).toInstant().toEpochMilli()
}
