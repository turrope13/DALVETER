package ru.dikora.app.data.planner

import java.math.BigDecimal
import java.math.RoundingMode

/** Optional user-entered estimates; absence is distinct from zero. */
data class TripResourceProfile(
    val participants: Int = 1,
    val waterRate: BigDecimal? = null,
    val foodRate: BigDecimal? = null,
    val costRate: BigDecimal? = null,
    val reservePercent: Int = 0,
    val waterStock: BigDecimal? = null,
    val foodStock: BigDecimal? = null,
    val budgetStock: BigDecimal? = null,
    val fixedCost: BigDecimal? = null
) {
    /** A known subtotal is not a complete budget. Explicit zero means the component is known. */
    val budgetIsPartial: Boolean get() = (costRate == null) != (fixedCost == null)

    fun isValid(): Boolean = participants in 1..1000 && reservePercent in 0..100 &&
        listOf(waterRate, foodRate, costRate, waterStock, foodStock, budgetStock, fixedCost).all {
            it == null || (it.signum() >= 0 && it <= BigDecimal("1000000") && it.scale() in 0..4)
        }
}

fun parseTripResourceProfile(participants: String, water: String, food: String, cost: String,
    reserve: String, waterStock: String, foodStock: String, budgetStock: String, fixedCost: String): TripResourceProfile? {
    // Reject oversized optional fields before isBlank, trimming or decimal conversion.
    if (listOf(participants, reserve, water, food, cost, waterStock, foodStock, budgetStock, fixedCost).any {
        it.length > MAX_RESOURCE_INPUT_LENGTH
    }) return null
    val count = participants.trim().toIntOrNull() ?: return null
    val percent = reserve.trim().toIntOrNull() ?: return null
    val raw = listOf(water, food, cost, waterStock, foodStock, budgetStock, fixedCost)
    val values = raw.map { if (it.isBlank()) null else parseExpeditionRate(it) ?: return null }
    return TripResourceProfile(count, values[0], values[1], values[2], percent, values[3], values[4], values[5], values[6])
        .takeIf { it.isValid() }
}

/** Reserve applies to both entered daily and one-off costs. Round only once. */
fun estimateTripProfile(durationMinutes: Int, profile: TripResourceProfile): ExpeditionResources? {
    if (!profile.isValid()) return null
    val base = estimateExpeditionResources(durationMinutes, profile.participants, profile.waterRate,
        profile.foodRate, null, profile.reservePercent) ?: return null
    val budget = if (profile.costRate == null && profile.fixedCost == null) null else {
        val minutes = BigDecimal.valueOf(durationMinutes.toLong() * profile.participants)
        val dailyNumerator = (profile.costRate ?: BigDecimal.ZERO).multiply(minutes)
        val fixedNumerator = (profile.fixedCost ?: BigDecimal.ZERO).multiply(BigDecimal("1440"))
        (dailyNumerator + fixedNumerator).multiply(BigDecimal.valueOf(100L + profile.reservePercent))
            .divide(BigDecimal("144000"), 2, RoundingMode.CEILING)
    }
    return base.copy(budget = budget)
}
