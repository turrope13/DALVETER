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

/** An older saved date may not be selectable by the current calendar widget. */
internal fun plannerInitialCalendarSelection(date: LocalDate, yearRange: IntRange): Long? =
    if (date.year in yearRange) date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() else null

/** Resolve an editor's calendar choice without silently moving it out of a clock gap.
 * If the wall time occurs twice, keep the existing offset when it is still valid there. */
internal fun resolvePlannerLocalStart(
    date: LocalDate, time: LocalTime, zone: ZoneId, previousStartsAt: Long
): Long? {
    val requested = LocalDateTime.of(date, time)
    val offsets = zone.rules.getValidOffsets(requested)
    if (offsets.isEmpty()) return null
    val previousOffset = Instant.ofEpochMilli(previousStartsAt).atZone(zone).offset
    return try {
        requested.toInstant(previousOffset.takeIf { it in offsets } ?: offsets.first()).toEpochMilli()
    } catch (_: ArithmeticException) {
        null
    }
}
