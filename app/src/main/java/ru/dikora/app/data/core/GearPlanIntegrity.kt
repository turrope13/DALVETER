package ru.dikora.app.data.core

data class GearPlanIntegrity(
    val missingItemReferences: Long,
    val missingKitReferences: Long?,
    val affectedPlans: Int?,
    val emptyKits: Int,
    val ambiguousItemReferences: Long = 0,
    val ambiguousKitReferences: Long? = null,
    val ambiguousItemIds: Int = 0,
    val ambiguousKitIds: Int = 0,
    val ambiguousPlanIds: Int? = null,
    val invalidOwnerRows: Int = 0,
    val repeatedReferences: Long = 0
)

/** Null plans means unavailable, not an empty planner. Counts references per owner. */
fun inspectGearPlanIntegrity(
    itemIds: Set<String>,
    kitItems: Map<String, Set<String>>,
    planKits: Map<String, Set<String>>?
): GearPlanIntegrity = GearPlanIntegrity(
    kitItems.values.sumOf { it.count { id -> id.isBlank() || id !in itemIds }.toLong() },
    planKits?.values?.sumOf { it.count { id -> id.isBlank() || id !in kitItems }.toLong() },
    planKits?.values?.count { it.any { id -> id.isBlank() || id !in kitItems } },
    kitItems.values.count { it.isEmpty() }
)

/** Do not collapse duplicate owners or targets into a map before validation. Null planner = unknown. */
internal fun inspectGearPlanRows(
    itemIds: List<String>, kitRows: List<Pair<String, List<String>>>, planRows: List<Pair<String, List<String>>>?
): GearPlanIntegrity {
    val items = itemIds.filter(String::isNotBlank).groupingBy { it }.eachCount()
    val kits = kitRows.map { it.first }.filter(String::isNotBlank).groupingBy { it }.eachCount()
    val plans = planRows?.map { it.first }?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    val confirmedKits = kitRows.filter { kits[it.first] == 1 }
    val confirmedPlans = planRows?.filter { plans?.get(it.first) == 1 }
    fun missing(id: String, counts: Map<String, Int>) = id.isBlank() || counts[id] == null
    fun ambiguous(id: String, counts: Map<String, Int>) = (counts[id] ?: 0) > 1
    fun repeatCount(rows: List<Pair<String, List<String>>>) = rows.sumOf { (_, refs) -> (refs.size - refs.distinct().size).toLong() }
    return GearPlanIntegrity(
        missingItemReferences = confirmedKits.sumOf { (_, refs) -> refs.distinct().count { missing(it, items) }.toLong() },
        missingKitReferences = confirmedPlans?.sumOf { (_, refs) -> refs.distinct().count { missing(it, kits) }.toLong() },
        affectedPlans = confirmedPlans?.count { (_, refs) -> refs.any { missing(it, kits) || ambiguous(it, kits) } },
        emptyKits = confirmedKits.count { it.second.isEmpty() },
        ambiguousItemReferences = confirmedKits.sumOf { (_, refs) -> refs.distinct().count { ambiguous(it, items) }.toLong() },
        ambiguousKitReferences = confirmedPlans?.sumOf { (_, refs) -> refs.distinct().count { ambiguous(it, kits) }.toLong() },
        ambiguousItemIds = items.values.count { it > 1 }, ambiguousKitIds = kits.values.count { it > 1 },
        ambiguousPlanIds = plans?.values?.count { it > 1 },
        invalidOwnerRows = itemIds.count(String::isBlank) + kitRows.count { it.first.isBlank() } + (planRows?.count { it.first.isBlank() } ?: 0),
        repeatedReferences = repeatCount(kitRows) + (planRows?.let(::repeatCount) ?: 0L)
    )
}
