package ru.dikora.app.data.gear

/** Mass arithmetic only; equal shares do not imply a feasible or safe packing assignment. */
enum class GearGroupLimitStatus { NOT_SET, UNKNOWN, EXCEEDED, TOTAL_WITHIN_LIMIT }

data class GearGroupLoad(val participants: Int, val knownAverageGramsRoundedUp: Long,
    val completeAverageGramsRoundedUp: Long?, val capacityGrams: Long?,
    val knownExcessGrams: Long?, val remainingGrams: Long?, val status: GearGroupLimitStatus)

fun estimateGearGroupLoad(knownGrams: Long, completeGrams: Long?, participants: Int,
    perPersonLimitGrams: Long?): GearGroupLoad? {
    if (knownGrams < 0 || (completeGrams != null && completeGrams != knownGrams) ||
        participants !in 1..1000 || (perPersonLimitGrams != null && perPersonLimitGrams !in 0L..100_000_000L)) return null
    // Quotient and remainder avoid overflowing Long.MAX_VALUE when rounding up.
    val average = knownGrams / participants + if (knownGrams % participants == 0L) 0L else 1L
    val capacity = perPersonLimitGrams?.times(participants.toLong())
    val status = when {
        capacity == null -> GearGroupLimitStatus.NOT_SET
        knownGrams > capacity -> GearGroupLimitStatus.EXCEEDED
        completeGrams == null -> GearGroupLimitStatus.UNKNOWN
        else -> GearGroupLimitStatus.TOTAL_WITHIN_LIMIT
    }
    return GearGroupLoad(participants, average, average.takeIf { completeGrams != null }, capacity,
        capacity?.let { (knownGrams - it).coerceAtLeast(0L) },
        capacity?.takeIf { completeGrams != null }?.let { (it - knownGrams).coerceAtLeast(0L) }, status)
}

/** Strict unsigned integer form. Blank optional values are handled explicitly by the caller. */
internal fun parseGearUnsignedInput(raw: String, maxDigits: Int, maximum: Long): Long? {
    if (maxDigits !in 1..19 || maximum < 0 || raw.length !in 1..maxDigits || raw.any { it !in '0'..'9' }) return null
    return raw.toLongOrNull()?.takeIf { it <= maximum }
}
