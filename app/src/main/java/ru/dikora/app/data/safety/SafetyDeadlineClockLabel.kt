package ru.dikora.app.data.safety

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val deadlineLabel = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale("ru"))
private val deadlineOffset = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)

/** Disambiguate repeated local times without changing ordinary labels or stored deadlines. */
internal fun formatSafetyDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    val label = deadlineLabel.format(time)
    return if (zone.rules.getValidOffsets(time.toLocalDateTime()).size > 1)
        "$label UTC${deadlineOffset.format(time)}"
    else label
}
