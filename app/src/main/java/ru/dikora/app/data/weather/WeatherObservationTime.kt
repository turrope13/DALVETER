package ru.dikora.app.data.weather

import java.time.LocalDateTime
import java.time.ZoneId

internal fun resolveWeatherObservationTime(previous: Long, selected: LocalDateTime, zone: ZoneId): Long? =
    selected.atZone(zone).toInstant().toEpochMilli()
