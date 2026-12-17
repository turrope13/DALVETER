package ru.dikora.app.data.journal

import ru.dikora.app.data.planner.PlannerPlan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Analytics period is based on the local calendar date of the start of an outing. */
enum class JournalDashboardPeriod(val label: String, val days: Long?) {
    ALL("Всё время", null), DAYS_30("30 дней", 30), DAYS_90("90 дней", 90), YEAR("Этот год", null)
}

data class JournalDashboardScope(val outings: List<OutingEntity>, val excludedIdentities: Int)

fun selectJournalDashboard(outings: List<OutingEntity>, period: JournalDashboardPeriod, kind: OutingKind?, today: LocalDate, zone: ZoneId): JournalDashboardScope {
    val confirmed = unambiguousJournalOutings(outings)
    val start = when (period) {
        JournalDashboardPeriod.ALL -> null
        JournalDashboardPeriod.YEAR -> today.withDayOfYear(1)
        else -> today.minusDays(requireNotNull(period.days) - 1)
    }
    val selected = confirmed.filter { outing ->
        val date = Instant.ofEpochMilli(outing.startedAt).atZone(zone).toLocalDate()
        (kind == null || outing.kind == kind) && (start == null || (date >= start && date <= today))
    }.sortedWith(compareByDescending<OutingEntity> { it.startedAt }.thenBy { it.id })
    return JournalDashboardScope(selected, outings.map { it.id }.distinct().size - confirmed.size)
}

data class JournalPlanCoverage(val linkedOutings: Int, val unlinkedOutings: Int, val uncertainOutings: Int, val linkedCompletedOutings: Int, val multiplePlanOutings: Int, val plansWithEvidence: Int, val excludedPlanIdentities: Int)

/** Read-only reconciliation. A plan link is evidence of association, not proof of goal completion. */
fun journalPlanCoverage(outings: List<OutingEntity>, plans: List<PlannerPlan>): JournalPlanCoverage {
    val selected = unambiguousJournalOutings(outings)
    val grouped = plans.distinct().groupBy { it.id }
    val valid = grouped.filter { (id, rows) -> id.isNotBlank() && rows.size == 1 }.values.map { it.single() }
    val invalid = grouped.filter { (id, rows) -> id.isBlank() || rows.size != 1 }
    val uncertainIds = invalid.values.flatten().flatMap { it.linkedOutingIds }.toHashSet()
    val plansByOuting = mutableMapOf<String, MutableSet<String>>()
    valid.forEach { plan -> plan.linkedOutingIds.forEach { id -> plansByOuting.getOrPut(id) { hashSetOf() }.add(plan.id) } }
    val linked = selected.filter { plansByOuting[it.id].orEmpty().isNotEmpty() }
    val uncertain = selected.count { it.id in uncertainIds && plansByOuting[it.id].orEmpty().isEmpty() }
    return JournalPlanCoverage(linked.size, selected.size - linked.size - uncertain, uncertain,
        linked.count { it.status == OutingStatus.COMPLETED }, linked.count { plansByOuting[it.id].orEmpty().size > 1 },
        linked.flatMap { plansByOuting[it.id].orEmpty() }.toSet().size, invalid.size)
}
