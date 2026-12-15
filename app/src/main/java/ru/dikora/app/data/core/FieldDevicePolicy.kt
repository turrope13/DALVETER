package ru.dikora.app.data.core

import kotlin.math.floor

data class FieldBatteryReading(val percent: Int, val plugged: Boolean?)

/** Invalid or absent Android extras remain unknown. */
fun fieldBatteryReading(level: Int, scale: Int, plugged: Int?): FieldBatteryReading? {
    if (scale <= 0 || level !in 0..scale) return null
    return FieldBatteryReading((level.toLong() * 100 / scale).toInt(), plugged?.takeIf { it >= 0 }?.let { it != 0 })
}

data class FieldBatteryEstimate(val drainPercentPerHour: Double, val minutesToReserve: Long, val alreadyAtReserve: Boolean)

/** Manual discharge sample. Includes one percentage-point allowance for integer display rounding.
 * This is a conservative arithmetic projection, not a measured runtime or guaranteed reserve. */
fun estimateFieldBatteryRuntime(earlier: Int, current: Int, minutes: Int, reserve: Int,
    uninterruptedDischarge: Boolean): FieldBatteryEstimate? {
    if (!uninterruptedDischarge || earlier !in 0..100 || current !in 0..100 || reserve !in 0..100 || minutes !in 30..1440) return null
    val drop = earlier - current
    if (drop < 2) return null
    val drain = (drop + 1) * 60.0 / minutes
    val available = (current - reserve - 1).coerceAtLeast(0)
    val remaining = floor(available * minutes.toDouble() / (drop + 1)).toLong()
    return FieldBatteryEstimate(drain, remaining, current <= reserve)
}
