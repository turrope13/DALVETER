package ru.dikora.app.data.safety

import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun formatSafetyDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).apply {
        timeZone = TimeZone.getTimeZone(zone)
    }.format(Date(millis))
