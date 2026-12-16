package ru.dikora.app.data.planner

import java.math.BigDecimal
import java.math.RoundingMode

data class ExpeditionResources(
    val participantDays: BigDecimal,
    val waterLiters: BigDecimal?,
    val foodKilograms: BigDecimal?,
    val budget: BigDecimal?
)

/** Elapsed trip duration, not a calendar-day count or a safety assessment. */
fun plannedExpeditionEnd(startsAt: Long, durationMinutes: Int): Long? {
    if (durationMinutes !in 1..525_600) return null
    val millis = durationMinutes.toLong() * 60_000L
    if (startsAt > Long.MAX_VALUE - millis) return null
    return startsAt + millis
}

/** User-supplied rates only. Round estimated quantities upward to 0.01 units. */
fun estimateExpeditionResources(
    durationMinutes: Int,
    participants: Int,
    waterPerPersonDay: BigDecimal?,
    foodPerPersonDay: BigDecimal?,
    costPerPersonDay: BigDecimal?,
    reservePercent: Int
): ExpeditionResources? {
    if (durationMinutes !in 1..525_600 || participants !in 1..1000 || reservePercent !in 0..100) return null
    val rates = listOf(waterPerPersonDay, foodPerPersonDay, costPerPersonDay)
    if (rates.any { it != null && (it.signum() < 0 || it > BigDecimal("1000000") || it.scale() !in 0..4) }) return null
    val personMinutes = BigDecimal.valueOf(durationMinutes.toLong() * participants)
    val dayMinutes = BigDecimal("1440")
    val multiplier = BigDecimal.valueOf(100L + reservePercent).movePointLeft(2)
    fun total(rate: BigDecimal?): BigDecimal? = rate?.multiply(personMinutes)?.multiply(multiplier)
        ?.divide(dayMinutes, 2, RoundingMode.CEILING)
    return ExpeditionResources(personMinutes.divide(dayMinutes, 2, RoundingMode.CEILING),
        total(waterPerPersonDay), total(foodPerPersonDay), total(costPerPersonDay))
}

/** Accept ordinary nonnegative decimal input in Russian or international notation. */
internal const val MAX_RESOURCE_INPUT_LENGTH = 64

/** Keep oversized input invalid instead of silently turning it into a different valid value. */
internal fun boundedExpeditionInput(raw: String): String = raw.take(MAX_RESOURCE_INPUT_LENGTH + 1)

private val expeditionRatePattern = Regex(
    "(?:[0-9]{1,7}|[1-9][0-9]{0,2}([ \u00A0\u202F])[0-9]{3}(?:\\1[0-9]{3})?)(?:[.,][0-9]{1,4})?"
)

fun parseExpeditionRate(raw: String): BigDecimal? {
    if (raw.length > MAX_RESOURCE_INPUT_LENGTH) return null
    val value = raw.trim()
    if (!expeditionRatePattern.matches(value)) return null
    val normalized = value.filterNot { it == ' ' || it == '\u00A0' || it == '\u202F' }.replace(',', '.')
    return normalized.toBigDecimalOrNull()?.takeIf { it <= BigDecimal("1000000") }
}

/** Comparison with a calculated target, not a safety assessment. */
data class ExpeditionStockBalance(val target: BigDecimal, val available: BigDecimal, val deficit: BigDecimal, val surplus: BigDecimal)
fun compareExpeditionStock(target: BigDecimal?, available: BigDecimal?): ExpeditionStockBalance? {
    if (target == null || available == null || target.signum() < 0 || available.signum() < 0 ||
        target.scale() !in -MAX_RESOURCE_INPUT_LENGTH..MAX_RESOURCE_INPUT_LENGTH ||
        available > BigDecimal("1000000") || available.scale() !in 0..4) return null
    val difference = available.subtract(target)
    return ExpeditionStockBalance(target, available, difference.negate().max(BigDecimal.ZERO), difference.max(BigDecimal.ZERO))
}
