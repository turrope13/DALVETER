package ru.dikora.app.data.gear

import java.math.BigDecimal

/** Values are the amounts stored per inventory record, not assumed unit prices. */
data class GearValueSummary(val positions: Int, val units: Long, val knownCost: BigDecimal,
    val unknownCostIds: Set<String>, val excludedIds: Set<String>) {
    val completeCost: BigDecimal? get() = knownCost.takeIf { unknownCostIds.isEmpty() && excludedIds.isEmpty() }
    val pricedPositions: Int get() = positions - unknownCostIds.size
}

private fun confirmedGear(items: List<GearItem>): Map<String, GearItem> = items.distinct().groupBy { it.id }
    .mapNotNull { (id, rows) -> rows.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }?.let { id to it } }.toMap()

fun summarizeGearValues(items: List<GearItem>): GearValueSummary {
    val confirmed = confirmedGear(items)
    return summarizeConfirmed(confirmed, items.map { it.id }.toSet() - confirmed.keys)
}

private fun summarizeConfirmed(items: Map<String, GearItem>, excluded: Set<String>): GearValueSummary {
    var known = BigDecimal.ZERO
    val unknown = linkedSetOf<String>()
    for ((id, item) in items) {
        val cost = item.cost
        if (cost == null || !cost.isFinite() || cost < 0.0) unknown.add(id)
        else known = known.add(BigDecimal.valueOf(cost))
    }
    return GearValueSummary(items.size, items.values.sumOf { it.quantity.toLong() }, known, unknown, excluded)
}

data class GearKitReview(val values: GearValueSummary, val unresolvedIds: Set<String>,
    val outOfStockIds: Set<String>, val repairIds: Set<String>, val wornIds: Set<String>)
data class GearKitComparison(val left: GearKitReview, val right: GearKitReview,
    val sharedIds: Set<String>, val leftOnlyIds: Set<String>, val rightOnlyIds: Set<String>, val names: Map<String, String>)

fun compareGearKits(left: GearKit, right: GearKit, inventory: List<GearItem>): GearKitComparison {
    val confirmed = confirmedGear(inventory)
    val l = left.itemIds.toSet(); val r = right.itemIds.toSet()
    fun review(ids: Set<String>): GearKitReview {
        val present = confirmed.filterKeys { it in ids }
        val missing = ids - present.keys
        return GearKitReview(summarizeConfirmed(present, missing), missing,
            present.filterValues { it.quantity == 0 }.keys,
            present.filterValues { it.condition == GearCondition.REPAIR }.keys,
            present.filterValues { it.condition == GearCondition.WORN }.keys)
    }
    return GearKitComparison(review(l), review(r), l intersect r, l - r, r - l,
        confirmed.filterKeys { it in l || it in r }.mapValues { it.value.name })
}

data class GearPackingDetails(val shortages: List<GearPackLine>, val unknownStock: List<GearPackLine>,
    val unknownWeight: List<GearPackLine>, val conditionIssues: List<GearPackLine>)

fun reviewPackingDetails(estimate: GearPackEstimate): GearPackingDetails {
    val active = estimate.lines.filter { it.requested > 0 }
    return GearPackingDetails(active.filter { (it.shortage ?: 0) > 0 }, active.filter { it.available == null },
        active.filter { it.unitGrams == null }, active.filter { it.condition == GearCondition.REPAIR || it.condition == GearCondition.WORN })
}

/** A short, bounded display for very large/small imported values; no price conversion. */
fun formatGearRecordedValue(value: BigDecimal): String = value.stripTrailingZeros().let {
    if (it.precision() - it.scale() > 15 || it.scale() > 12) it.round(java.math.MathContext(12)).toEngineeringString()
    else it.toPlainString()
}

enum class GearKitIssueCause(val label: String) {
    UNCONFIRMED("Запись недоступна"),
    OUT_OF_STOCK("Нет в наличии"),
    REPAIR("Требуется ремонт"),
    WORN("Износ")
}

data class GearKitIssue(val position: Int, val name: String?, val causes: List<GearKitIssueCause>)

/** Only recorded stock/condition evidence, in the original kit's unique slot order. */
fun gearKitIssueRows(kit: GearKit, review: GearKitReview, names: Map<String, String>): List<GearKitIssue> =
    kit.itemIds.distinct().mapIndexedNotNull { index, id ->
        if (id in review.unresolvedIds) {
            GearKitIssue(index + 1, null, listOf(GearKitIssueCause.UNCONFIRMED))
        } else {
            val causes = buildList {
                if (id in review.outOfStockIds) add(GearKitIssueCause.OUT_OF_STOCK)
                if (id in review.repairIds) add(GearKitIssueCause.REPAIR)
                if (id in review.wornIds) add(GearKitIssueCause.WORN)
            }
            if (causes.isEmpty()) null else GearKitIssue(index + 1, names[id]?.takeIf { it.isNotBlank() }, causes)
        }
    }
