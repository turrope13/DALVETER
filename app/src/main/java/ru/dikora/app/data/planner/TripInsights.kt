package ru.dikora.app.data.planner

import java.math.BigDecimal

/** Advisory only: overlapping planned times do not imply a booking or safety problem. */
data class TripScheduleInsight(val conflictCount: Int, val samples: List<PlannerPlan>)

/** Reject ambiguous IDs and malformed intervals. Half-open intervals permit back-to-back trips. */
class TripScheduleIndex(plans: List<PlannerPlan>) {
    private data class Interval(val plan: PlannerPlan, val end: Long)
    private val intervals = plans.groupBy { it.id }.values.mapNotNull { rows ->
        val plan = rows.singleOrNull() ?: return@mapNotNull null
        if (plan.id.isBlank() || plan.status in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED, PlannerStatus.DRAFT)) return@mapNotNull null
        val end = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes) ?: return@mapNotNull null
        Interval(plan, end)
    }.sortedWith(compareBy<Interval> { it.plan.startsAt }.thenBy { it.plan.id })
    private val byId = intervals.associateBy { it.plan.id }
    private val starts = intervals.map { it.plan.startsAt }
    private val ends = intervals.map { it.end }.sorted()

    private fun bound(values: List<Long>, value: Long, inclusive: Boolean): Int {
        var low = 0
        var high = values.size
        while (low < high) {
            val mid = low + (high - low) / 2
            if (values[mid] < value || (inclusive && values[mid] == value)) low = mid + 1 else high = mid
        }
        return low
    }

    /** O(log n) per card after indexing. Null means no reliable active interval. */
    fun conflictCount(planId: String): Int? {
        val current = byId[planId] ?: return null
        return bound(starts, current.end, false) - bound(ends, current.plan.startsAt, true) - 1
    }

    /** Bounded preview, ordered by start; all conflicts are counted separately. */
    fun details(planId: String): TripScheduleInsight? {
        val current = byId[planId] ?: return null
        val count = conflictCount(planId) ?: return null
        if (count == 0) return TripScheduleInsight(0, emptyList())
        val samples = intervals.asSequence().takeWhile { it.plan.startsAt < current.end }
            .filter { it.plan.id != planId && it.end > current.plan.startsAt }.take(5).map { it.plan }.toList()
        return TripScheduleInsight(count, samples)
    }
}

/** Resource targets are based only on user-entered rates, never safety minima. */
enum class TripResourceKind(val label: String, val units: String) { WATER("Вода", "л"), FOOD("Еда", "кг"), BUDGET("Бюджет", "₽") }
enum class TripResourceState { TARGET_UNKNOWN, STOCK_UNKNOWN, DEFICIT, COVERED, PARTIAL_TARGET }
data class TripResourceInsight(val kind: TripResourceKind, val state: TripResourceState, val deficit: BigDecimal? = null, val partialTarget: Boolean = false)

fun tripResourceInsights(durationMinutes: Int, profile: TripResourceProfile?): List<TripResourceInsight>? {
    val resources = estimateTripProfile(durationMinutes, profile ?: return null) ?: return null
    val entries = listOf(Triple(TripResourceKind.WATER, resources.waterLiters, profile.waterStock),
        Triple(TripResourceKind.FOOD, resources.foodKilograms, profile.foodStock),
        Triple(TripResourceKind.BUDGET, resources.budget, profile.budgetStock))
    return entries.map { (kind, target, stock) ->
        val partial = kind == TripResourceKind.BUDGET && profile.budgetIsPartial
        when {
            target == null -> TripResourceInsight(kind, TripResourceState.TARGET_UNKNOWN)
            stock == null -> TripResourceInsight(kind, TripResourceState.STOCK_UNKNOWN, partialTarget = partial)
            else -> {
                val balance = checkNotNull(compareExpeditionStock(target, stock))
                if (balance.deficit.signum() > 0) TripResourceInsight(kind, TripResourceState.DEFICIT, balance.deficit, partial)
                else TripResourceInsight(kind, if (partial) TripResourceState.PARTIAL_TARGET else TripResourceState.COVERED, partialTarget = partial)
            }
        }
    }
}
