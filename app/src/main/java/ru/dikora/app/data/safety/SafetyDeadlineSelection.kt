package ru.dikora.app.data.safety

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Returns null when Android's picker selected a missing or ambiguous local minute.
 * The persisted deadline is an instant; confirming the same displayed minute keeps it exact. */
internal fun resolveSafetyDeadlineSelection(
    previous: Long?, year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: ZoneId
): Long? {
    val selected = try {
        LocalDateTime.of(year, month + 1, day, hour, minute)
    } catch (_: DateTimeException) {
        return null
    }
    if (previous != null && previous > 0L &&
        Instant.ofEpochMilli(previous).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES) == selected
    ) return previous
    // Do not normalize a gap or silently pick one of two possible instants.
    val offset = zone.rules.getValidOffsets(selected).singleOrNull() ?: return null
    val maxSupported = Instant.ofEpochMilli(Long.MAX_VALUE)
    val instant = selected.toInstant(offset)
    return if (instant > Instant.EPOCH && instant <= maxSupported) instant.toEpochMilli() else null
}
