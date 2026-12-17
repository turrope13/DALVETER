package ru.dikora.app.data.journal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Keeping the displayed date or minute preserves the exact instant, including overlap offset. */
internal fun applyJournalStartDate(startedAt: Long, date: LocalDate, zone: ZoneId): Long {
    val local = Instant.ofEpochMilli(startedAt).atZone(zone)
    if (date == local.toLocalDate()) return startedAt
    return date.atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
}

internal fun applyJournalStartMinute(startedAt: Long, hour: Int, minute: Int, zone: ZoneId): Long {
    val local = Instant.ofEpochMilli(startedAt).atZone(zone)
    if (hour == local.hour && minute == local.minute) return startedAt
    return local.toLocalDate().atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}
