package ru.dikora.app.data.planner

import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.core.LocalTextQuery

data class ChecklistReview(val valid: List<PlannerChecklistEntry>, val shown: List<PlannerChecklistEntry>, val invalidCount: Int)


/** Filter does not change marks, ordering or persisted entries. Ambiguous entries remain stored. */
fun reviewChecklist(entries: List<PlannerChecklistEntry>, query: String, pendingOnly: Boolean): ChecklistReview {
    val counts = entries.groupingBy { it.id }.eachCount()
    val valid = entries.filter { it.id.isNotBlank() && it.title.isNotBlank() && counts[it.id] == 1 }
    val preparedQuery = LocalTextQuery(query)
    return ChecklistReview(valid, valid.filter { (!pendingOnly || !it.isCompleted) && preparedQuery.matches(sequenceOf(it.title)) }, entries.size - valid.size)
}

fun canMutateChecklistEntry(entries: List<PlannerChecklistEntry>, id: String): Boolean =
    id.isNotBlank() && entries.count { it.id == id } == 1

data class TripDurationComparison(val outingId: String, val plannedMillis: Long, val actualMillis: Long) {
    val deltaMillis: Long get() = actualMillis - plannedMillis
}

/** One exact link only. Elapsed time includes pauses; current plan is not a historical snapshot. */
fun compareTripDuration(plan: PlannerPlan, liveOutings: List<PlannerOutingSummary>): TripDurationComparison? {
    if (plan.id.isBlank() || plan.durationMinutes <= 0) return null
    val id = plan.linkedOutingIds.singleOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val outing = liveOutings.singleOrNull { it.id == id } ?: return null
    if (outing.status != OutingStatus.COMPLETED.label) return null
    val end = outing.completedAt ?: return null
    val actual = runCatching { Math.subtractExact(end, outing.startedAt) }.getOrNull()?.takeIf { it >= 0L } ?: return null
    return TripDurationComparison(id, plan.durationMinutes.toLong() * 60_000L, actual)
}

data class TripDurationSummary(val compared: Int, val longer: Int, val shorter: Int, val equal: Int)

/** Aggregate only unambiguous one-to-one associations in the selected outing cohort. */
fun summarizeTripDurations(plans: List<PlannerPlan>, liveOutings: List<PlannerOutingSummary>, selectedIds: Set<String>): TripDurationSummary {
    val planCounts = plans.groupingBy { it.id }.eachCount()
    val references = plans.flatMap { it.linkedOutingIds.distinct() }.groupingBy { it }.eachCount()
    val outingGroups = liveOutings.groupBy { it.id }
    var longer = 0; var shorter = 0; var equal = 0
    for (plan in plans) {
        if (planCounts[plan.id] != 1) continue
        val id = plan.linkedOutingIds.singleOrNull() ?: continue
        if (id !in selectedIds || references[id] != 1) continue
        val comparison = compareTripDuration(plan, outingGroups[id].orEmpty()) ?: continue
        when { comparison.deltaMillis > 0L -> longer++; comparison.deltaMillis < 0L -> shorter++; else -> equal++ }
    }
    return TripDurationSummary(longer + shorter + equal, longer, shorter, equal)
}

/** Remove a user-selected reference, not the underlying journal record. Reject stale plans. */
fun unlinkOutingReference(current: PlannerPlan, expected: PlannerPlan, outingId: String): PlannerPlan {
    require(current == expected) { "План изменился. Открой актуальную версию." }
    require(outingId.isNotBlank() && outingId in current.linkedOutingIds) { "Связь не найдена." }
    return current.copy(linkedOutingIds = current.linkedOutingIds.filterNot { it == outingId })
}
