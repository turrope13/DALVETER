package ru.dikora.app.data.journal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal fun applyJournalStartDate(startedAt: Long, date: LocalDate, zone: ZoneId): Long {
    val local = Instant.ofEpochMilli(startedAt).atZone(zone)
    return date.atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
}

internal fun applyJournalStartMinute(startedAt: Long, hour: Int, minute: Int, zone: ZoneId): Long {
    val local = Instant.ofEpochMilli(startedAt).atZone(zone)
    return local.toLocalDate().atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}
