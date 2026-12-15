package ru.dikora.app.data.core

import java.math.BigDecimal
import java.math.RoundingMode

data class FieldFuelRange(val withoutReserveKm: BigDecimal, val withReserveKm: BigDecimal)

/** Arithmetic only: reserve is an additional percentage of the planned fuel consumption,
 * not a percentage of the tank. Distances round down to avoid overstating available range. */
fun estimateFieldFuelRange(availableLiters: BigDecimal, litersPer100Km: BigDecimal,
    reservePercent: Int): FieldFuelRange? {
    if (availableLiters.scale() !in 0..6 || litersPer100Km.scale() !in 0..6 ||
        availableLiters.signum() < 0 || availableLiters > BigDecimal("10000") ||
        litersPer100Km < BigDecimal("0.01") || litersPer100Km > BigDecimal("1000") ||
        reservePercent !in 0..100) return null
    val hundred = BigDecimal("100")
    val distance = availableLiters.multiply(hundred)
    val rawKm = distance.divide(litersPer100Km, 2, RoundingMode.DOWN)
    val plannedKm = distance.multiply(hundred).divide(
        litersPer100Km.multiply(BigDecimal.valueOf(100L + reservePercent)), 2, RoundingMode.DOWN)
    return FieldFuelRange(rawKm, plannedKm)
}
