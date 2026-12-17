package ru.dikora.app.data.gear

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Material DatePicker and the maintenance sidecar represent calendar days as UTC midnight. */
internal fun initialGearMaintenanceDate(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC)
        .toInstant().toEpochMilli()

internal fun gearMaintenanceUtcDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun displayedGearMaintenanceDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
    // Keep the established local display for legacy records that contain an actual instant.
    val displayZone = if (millis == gearMaintenanceUtcDay(millis)) ZoneOffset.UTC else zone
    return Instant.ofEpochMilli(millis).atZone(displayZone).toLocalDate()
}

internal fun isGearMaintenanceDateAllowed(
    millis: Long,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault()
): Boolean {
    if (millis <= 0L) return false
    return if (millis == gearMaintenanceUtcDay(millis)) {
        millis <= initialGearMaintenanceDate(nowMillis, zone)
    } else {
        millis <= nowMillis
    }
}
