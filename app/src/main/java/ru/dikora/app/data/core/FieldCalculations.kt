package ru.dikora.app.data.core

import java.math.BigDecimal
import java.math.RoundingMode

// Bound precision before arithmetic, even for direct callers not using the text parser.
private fun BigDecimal.isFieldPrecisionValid(): Boolean = scale() in 0..6

private fun BigDecimal.isFieldValueIn(minimum: BigDecimal, maximum: BigDecimal): Boolean =
    isFieldPrecisionValid() && this in minimum..maximum

private fun BigDecimal.isFieldPositiveUpTo(maximum: BigDecimal): Boolean =
    isFieldPrecisionValid() && signum() > 0 && this <= maximum

private fun BigDecimal.isFieldNonnegativeUpTo(maximum: BigDecimal): Boolean =
    isFieldValueIn(BigDecimal.ZERO, maximum)

private val FIELD_MAX_DISTANCE_KM = BigDecimal("10000")
private val FIELD_MAX_ENERGY_WH = BigDecimal("1000000")
private val FIELD_MIN_SPEED_OR_POWER = BigDecimal("0.01")
private val FIELD_MAX_RATE = BigDecimal("1000")

private fun validFieldDistance(distance: BigDecimal): Boolean =
    distance.isFieldNonnegativeUpTo(FIELD_MAX_DISTANCE_KM)

private fun validTravelEstimate(travel: FieldTravelEstimate): Boolean =
    travel.movingMinutes >= 0 && travel.totalMinutes >= travel.movingMinutes
private const val FIELD_RAW_INPUT_LIMIT = 64
private val fieldDecimalPattern = Regex("[0-9]{1,8}(?:\\.[0-9]{1,6})?")
private val fieldMoneyPattern = Regex("(?:[0-9]{1,9}|1000000000)(?:[.,][0-9]{1,2})?")

data class FieldTravelEstimate(val movingMinutes: Long, val totalMinutes: Long)

/** Arithmetic estimate based on supplied distance and moving speed, not a route or ETA guarantee. */
fun estimateFieldTravel(distanceKm: BigDecimal, speedKmh: BigDecimal, breakMinutes: Int): FieldTravelEstimate? {
    if (!validFieldDistance(distanceKm) ||
        !speedKmh.isFieldValueIn(FIELD_MIN_SPEED_OR_POWER, BigDecimal("300")) ||
        breakMinutes !in 0..10080) return null
    val moving = distanceKm.multiply(BigDecimal("60")).divide(speedKmh, 0, RoundingMode.CEILING).longValueExact()
    return FieldTravelEstimate(moving, moving + breakMinutes)
}

/** A straight measured segment on a map, not terrain distance. */
fun mapScaleDistanceMeters(mapCentimeters: BigDecimal, denominator: Long): BigDecimal? {
    if (!mapCentimeters.isFieldNonnegativeUpTo(FIELD_MAX_DISTANCE_KM) ||
        denominator !in 1L..100_000_000L) return null
    return mapCentimeters.multiply(BigDecimal.valueOf(denominator)).movePointLeft(2).stripTrailingZeros()
}

fun parseFieldDecimal(text: String): BigDecimal? {
    if (text.length > FIELD_RAW_INPUT_LIMIT) return null
    val normalized = text.trim().replace(',', '.')
    if (!normalized.matches(fieldDecimalPattern)) return null
    return normalized.toBigDecimalOrNull()
}


/** User-provided consumption per 100 km; includes an explicit reserve, not a range guarantee. */
data class FieldFuelEstimate(val requiredLiters: BigDecimal, val withReserveLiters: BigDecimal)

fun estimateFieldFuel(distanceKm: BigDecimal, litersPer100Km: BigDecimal, reservePercent: Int): FieldFuelEstimate? {
    if (!validFieldDistance(distanceKm) || !litersPer100Km.isFieldPositiveUpTo(FIELD_MAX_RATE) ||
        reservePercent !in 0..100) return null
    val raw = distanceKm.multiply(litersPer100Km).movePointLeft(2)
    return FieldFuelEstimate(raw.setScale(2, RoundingMode.CEILING),
        raw.multiply(BigDecimal.valueOf(100L + reservePercent)).movePointLeft(2).setScale(2, RoundingMode.CEILING))
}

/** Convert charge capacity at the explicitly supplied nominal voltage, not USB output voltage.
 * Round down only at the arithmetic precision boundary so energy is never overstated. */
fun fieldBatteryCapacityWh(capacityMah: BigDecimal, nominalVoltage: BigDecimal): BigDecimal? {
    if (!capacityMah.isFieldValueIn(BigDecimal.ONE, BigDecimal("100000000")) ||
        !nominalVoltage.isFieldValueIn(BigDecimal("0.1"), FIELD_MAX_RATE)) return null
    val wh = capacityMah.multiply(nominalVoltage).movePointLeft(3)
    if (wh > FIELD_MAX_ENERGY_WH) return null
    return wh.setScale(6, RoundingMode.DOWN)
}

/** Nominal energy budget using Wh rather than incompatible mAh ratings across voltages. */
data class FieldPowerEstimate(val usableWh: BigDecimal, val runtimeHours: BigDecimal)

fun estimateFieldPower(capacityWh: BigDecimal, averageWatts: BigDecimal, usablePercent: Int): FieldPowerEstimate? {
    if (!capacityWh.isFieldNonnegativeUpTo(FIELD_MAX_ENERGY_WH) ||
        !averageWatts.isFieldValueIn(FIELD_MIN_SPEED_OR_POWER, BigDecimal("100000")) ||
        usablePercent !in 1..100) return null
    val usable = capacityWh.multiply(BigDecimal.valueOf(usablePercent.toLong())).movePointLeft(2)
    return FieldPowerEstimate(usable.setScale(2, RoundingMode.DOWN),
        usable.divide(averageWatts, 2, RoundingMode.DOWN))
}

/** Geometric length with a user-selected multiplier; not a terrain or travel model. */
data class FieldRouteBudget(val estimatedKm: BigDecimal, val travel: FieldTravelEstimate, val fuel: FieldFuelEstimate?)
fun estimateFieldRouteBudget(geometryMeters: Double?, distanceMultiplier: BigDecimal,
    speedKmh: BigDecimal, breakMinutes: Int, litersPer100Km: BigDecimal?, reservePercent: Int): FieldRouteBudget? {
    val geometry = geometryMeters?.takeIf { it.isFinite() && it in 0.0..10_000_000.0 } ?: return null
    if (!distanceMultiplier.isFieldValueIn(BigDecimal.ONE, BigDecimal("10")) ||
        reservePercent !in 0..100) return null
    val km = BigDecimal.valueOf(geometry).movePointLeft(3).multiply(distanceMultiplier).setScale(3, RoundingMode.CEILING)
    val travel = estimateFieldTravel(km, speedKmh, breakMinutes) ?: return null
    val fuel = if (litersPer100Km == null) null else estimateFieldFuel(km, litersPer100Km, reservePercent) ?: return null
    return FieldRouteBudget(km, travel, fuel)
}

/** Arithmetic stock estimate from a user-entered daily rate, not a safe intake recommendation. */
data class FieldSupplyEstimate(val required: BigDecimal, val deficit: BigDecimal?, val surplus: BigDecimal?)
fun estimateFieldSupplies(hours: BigDecimal, participants: Int, dailyRate: BigDecimal,
    available: BigDecimal?, reservePercent: Int): FieldSupplyEstimate? {
    val validRates = hours.isFieldPositiveUpTo(BigDecimal("720")) &&
        dailyRate.isFieldPositiveUpTo(FIELD_MAX_RATE)
    val validStock = available?.isFieldNonnegativeUpTo(FIELD_MAX_ENERGY_WH) ?: true
    if (!validRates || !validStock || participants !in 1..100 || reservePercent !in 0..100) return null
    val required = hours.multiply(BigDecimal.valueOf(participants.toLong())).multiply(dailyRate)
        .multiply(BigDecimal.valueOf(100L + reservePercent)).divide(BigDecimal("2400"), 2, RoundingMode.CEILING)
    val balance = available?.subtract(required)
    return FieldSupplyEstimate(required, balance?.negate()?.max(BigDecimal.ZERO.setScale(2)),
        balance?.max(BigDecimal.ZERO.setScale(2)))
}

/** Comparison against the user's plan, not a guarantee of available time. */
data class TripPlanComparison(val remainingMinutes: Long, val overrunMinutes: Long)
fun compareTripToPlan(travel: FieldTravelEstimate?, planMinutes: Int?): TripPlanComparison? {
    if (travel == null || planMinutes == null) return null
    if (planMinutes !in 1..525_600 || !validTravelEstimate(travel)) return null
    val difference = planMinutes.toLong() - travel.totalMinutes
    return TripPlanComparison(difference.coerceAtLeast(0), (-difference).coerceAtLeast(0))
}

/** Parallel Pack arithmetic adapted to Android. Amounts are integer kopecks, never Double.
 * This is a calculator, not an expense journal or a commitment of funds. */
private const val FIELD_MAX_AMOUNT_KOPECKS = 100_000_000_000L
fun parseFieldMoneyKopecks(text: String): Long? {
    val clean = text.takeIf { it.length <= FIELD_RAW_INPUT_LIMIT }?.trim()
        ?.takeIf(fieldMoneyPattern::matches) ?: return null
    val parts = clean.replace(',', '.').split('.')
    // The full-match grammar bounds both components before conversion.
    val rubles = parts[0].toLong()
    val kopecks = parts.getOrElse(1) { "" }.padEnd(2, '0').toLong()
    return (rubles * 100 + kopecks).takeIf { it <= FIELD_MAX_AMOUNT_KOPECKS }
}

data class FieldBudgetEstimate(val totalKopecks: Long, val remainingKopecks: Long, val overrunKopecks: Long)
fun estimateFieldBudget(budgetKopecks: Long, categoryCosts: List<Long>): FieldBudgetEstimate? {
    if (budgetKopecks !in 0..FIELD_MAX_AMOUNT_KOPECKS || categoryCosts.size != 5 ||
        categoryCosts.any { it !in 0..FIELD_MAX_AMOUNT_KOPECKS }) return null
    val total = categoryCosts.sum()
    return FieldBudgetEstimate(total, (budgetKopecks - total).coerceAtLeast(0L), (total - budgetKopecks).coerceAtLeast(0L))
}

fun formatFieldMoney(kopecks: Long): String {
    require(kopecks >= 0)
    return "${kopecks / 100},${(kopecks % 100).toString().padStart(2, '0')} ₽"
}

/** Equal shares are calculated in kopecks, with the remainder explicitly allocated.
 * Reserve is an additional planning amount, not money already spent. */
data class FieldGroupBudget(val baseKopecks: Long, val reserveKopecks: Long,
    val totalKopecks: Long, val remainingKopecks: Long, val overrunKopecks: Long,
    val participants: Int, val lowerShareKopecks: Long, val higherShareCount: Int) {
    val higherShareKopecks: Long get() = lowerShareKopecks + if (higherShareCount > 0) 1 else 0
}

fun estimateFieldGroupBudget(budgetKopecks: Long, categoryCosts: List<Long>,
    reservePercent: Int, participants: Int): FieldGroupBudget? {
    if (reservePercent !in 0..100 || participants !in 1..100) return null
    val base = estimateFieldBudget(budgetKopecks, categoryCosts)?.totalKopecks ?: return null
    // Inputs are bounded by estimateFieldBudget; intermediate multiplication fits Long.
    val reserve = (base * reservePercent + 99) / 100
    val total = base + reserve
    return FieldGroupBudget(base, reserve, total, (budgetKopecks-total).coerceAtLeast(0),
        (total-budgetKopecks).coerceAtLeast(0), participants, total/participants,
        (total % participants).toInt())
}

/** Comparison with manually supplied remaining time, never an assurance of safe return. */
data class FieldReturnBudget(val requiredMinutes: Long, val spareMinutes: Long, val shortfallMinutes: Long)
fun compareFieldReturnBudget(travel: FieldTravelEstimate?, availableMinutes: Int?, reserveMinutes: Int): FieldReturnBudget? {
    if (travel == null || availableMinutes == null) return null
    val validMinutes = availableMinutes in 0..525_600 && reserveMinutes in 0..10_080
    if (!validMinutes || !validTravelEstimate(travel) ||
        travel.totalMinutes > Long.MAX_VALUE - reserveMinutes) return null
    val required = travel.totalMinutes + reserveMinutes
    val available = availableMinutes.toLong()
    return FieldReturnBudget(required, (available - required).coerceAtLeast(0L), (required - available).coerceAtLeast(0L))
}
