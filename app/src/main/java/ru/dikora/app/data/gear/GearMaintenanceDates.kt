package ru.dikora.app.data.gear

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal fun initialGearMaintenanceDate(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    nowMillis

internal fun gearMaintenanceUtcDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun displayedGearMaintenanceDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

internal fun isGearMaintenanceDateAllowed(
    millis: Long,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault()
): Boolean = millis > 0L && millis <= nowMillis
