package ru.dikora.app.data.safety

import java.time.ZoneId
import java.util.Calendar
import java.util.TimeZone

/** Test seam for the Calendar conversion used by the current Safety dialog. */
internal fun resolveSafetyDeadlineSelection(
    previous: Long?, year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: ZoneId
): Long? = Calendar.getInstance(TimeZone.getTimeZone(zone.id)).apply {
    timeInMillis = previous ?: System.currentTimeMillis()
    set(Calendar.YEAR, year)
    set(Calendar.MONTH, month)
    set(Calendar.DAY_OF_MONTH, day)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
}.timeInMillis
