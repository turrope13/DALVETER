package ru.dikora.app.data.core

import kotlin.math.pow

const val FIELD_PRESSURE_TIMEOUT_MILLIS = 3_000L
private const val FIELD_PRESSURE_TIMEOUT_NANOS = FIELD_PRESSURE_TIMEOUT_MILLIS * 1_000_000L

fun isFieldPressureHpa(pressure: Double): Boolean = pressure.isFinite() && pressure in 300.0..1100.0

/** Same monotonic clock as SensorEvent.timestamp; accept only new, bounded, quality-reported data. */
fun isUsableFieldPressure(pressure: Double, accuracy: Int, eventNanos: Long, startNanos: Long, nowNanos: Long): Boolean =
    isFieldPressureHpa(pressure) && accuracy in 1..3 && startNanos >= 0L &&
        eventNanos >= startNanos && nowNanos >= eventNanos && nowNanos - startNanos < FIELD_PRESSURE_TIMEOUT_NANOS

/**
 * Standard-atmosphere pressure altitude (not surveyed elevation).
 * Adapted from Sol, Meteorology.getAltitude, Copyright (c) 2020 Kyle Corry, MIT.
 * https://github.com/kylecorry31/sol/tree/b3d288ac5bebeabe4439eb8853b25d00d43e3f3d
 * Uses Double inputs, bounded values and an explicit reference pressure.
 * See assets/licenses/sol-mit.txt for the original license.
 */
fun estimateFieldPressureAltitude(pressureHpa: Double, seaLevelPressureHpa: Double): Double? {
    if (!isFieldPressureHpa(pressureHpa) || !seaLevelPressureHpa.isFinite() || seaLevelPressureHpa !in 870.0..1085.0) return null
    return 44330.0 * (1 - (pressureHpa / seaLevelPressureHpa).pow(1.0 / 5.255))
}

/** Difference of two pressure altitudes at a common reference. Weather changes can dominate this result. */
fun estimateFieldPressureAltitudeChange(firstHpa: Double, secondHpa: Double, seaLevelPressureHpa: Double): Double? {
    val first = estimateFieldPressureAltitude(firstHpa, seaLevelPressureHpa) ?: return null
    val second = estimateFieldPressureAltitude(secondHpa, seaLevelPressureHpa) ?: return null
    return second - first
}
