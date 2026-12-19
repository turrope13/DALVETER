package ru.dikora.app.data.gear

/** Combines kit references and individually selected positions without double-counting shared gear. */
data class GearTripSelection(val itemIds: List<String>, val unresolvedKitIds: Set<String>)

/** Duplicate catalog IDs stay ambiguous even when the rows are identical. */
fun uniqueGearKitsById(kits: List<GearKit>): Map<String, GearKit> =
    kits.groupBy { it.id }.mapNotNull { (id, rows) ->
        rows.singleOrNull()?.takeIf { id.isNotBlank() }?.let { id to it }
    }.toMap()

fun resolveGearTripSelection(kitIds: Collection<String>, kits: List<GearKit>, extraIds: Collection<String>): GearTripSelection {
    val unique = uniqueGearKitsById(kits)
    val unresolved = linkedSetOf<String>()
    val selected = linkedSetOf<String>()
    for (id in kitIds.distinct()) {
        val kit = unique[id]
        if (kit == null) unresolved.add(id) else selected.addAll(kit.itemIds.filter { it.isNotBlank() })
    }
    selected.addAll(extraIds.filter { it.isNotBlank() })
    return GearTripSelection(selected.toList(), unresolved)
}

enum class GearWeightLimitStatus { NOT_SET, UNKNOWN, EXCEEDED, WITHIN_LIMIT }

data class GearPackingReview(
    val limitStatus: GearWeightLimitStatus,
    val knownExcessGrams: Long?,
    val remainingGrams: Long?,
    val repairPositions: Int,
    val wornPositions: Int,
    val unknownInventoryPositions: Int,
    val shortagePositions: Int,
    val unknownWeightPositions: Int,
    val heaviestKnown: List<GearPackLine>
)

/** A user-chosen mass limit, not a medical or safety recommendation. Unknown is never counted as zero. */
fun reviewGearPacking(estimate: GearPackEstimate, limitGrams: Long?, unresolvedKitCount: Int = 0): GearPackingReview? {
    if ((limitGrams != null && limitGrams !in 0L..100_000_000L) || unresolvedKitCount < 0) return null
    val active = estimate.lines.filter { it.requested > 0 }
    val complete = estimate.completeGrams != null && unresolvedKitCount == 0
    val status = when {
        limitGrams == null -> GearWeightLimitStatus.NOT_SET
        estimate.knownGrams > limitGrams -> GearWeightLimitStatus.EXCEEDED
        !complete -> GearWeightLimitStatus.UNKNOWN
        else -> GearWeightLimitStatus.WITHIN_LIMIT
    }
    return GearPackingReview(status,
        limitGrams?.let { (estimate.knownGrams - it).coerceAtLeast(0) },
        if (complete && limitGrams != null) (limitGrams - estimate.knownGrams).coerceAtLeast(0) else null,
        active.count { it.condition == GearCondition.REPAIR }, active.count { it.condition == GearCondition.WORN },
        active.count { it.available == null }, active.count { (it.shortage ?: 0) > 0 },
        active.count { it.unitGrams == null },
        active.filter { it.unitGrams != null }.sortedByDescending { it.unitGrams!! * it.requested }.take(3))
}
