package ru.dikora.app.data.safety

import ru.dikora.app.data.core.LocalTextQuery
internal enum class SafetyPlanFilter(val label: String) { ALL("Все"), ACTIVE("Активные"), ATTENTION("Требуют проверки"), HISTORY("История") }
internal data class SafetyPlanOverview(val plans: List<SafetyPlan>, val ambiguousIds: Int, val missingDeadline: Int, val missingContact: Int, val due: Int, val approaching: Int, val missingPlace: Int = 0)
/** Ambiguous identities cannot safely address a specific stored plan. */
internal fun safetyPlanOverview(plans: List<SafetyPlan>, now: Long, filter: SafetyPlanFilter): SafetyPlanOverview {
    val groups = plans.groupBy { it.id }
    val ambiguous = groups.values.filter { it.size != 1 || it.first().id.isBlank() }.sumOf { it.size }
    val unique = groups.values.mapNotNull { it.singleOrNull()?.takeIf { plan -> plan.id.isNotBlank() } }
    val active = unique.filter { it.status == SafetyPlanStatus.ACTIVE }
    fun rank(plan: SafetyPlan): Int = when (classifySafetyDeadline(plan, now)) {
        SafetyDeadlineStatus.DUE_OR_OVERDUE -> 0
        SafetyDeadlineStatus.APPROACHING -> 1
        SafetyDeadlineStatus.NOT_SET -> 2
        SafetyDeadlineStatus.UPCOMING -> 3
        SafetyDeadlineStatus.INACTIVE -> 4
    }
    val selected = unique.filter { plan -> when (filter) {
        SafetyPlanFilter.ALL -> true
        SafetyPlanFilter.ACTIVE -> plan.status == SafetyPlanStatus.ACTIVE
        SafetyPlanFilter.HISTORY -> plan.status != SafetyPlanStatus.ACTIVE
        SafetyPlanFilter.ATTENTION -> plan.status == SafetyPlanStatus.ACTIVE && (rank(plan) <= 2 || plan.trustedContact.isBlank() || plan.place.isBlank())
    } }.sortedWith(compareBy<SafetyPlan> { rank(it) }.thenBy { it.returnAt ?: Long.MAX_VALUE }.thenBy { it.id })
    return SafetyPlanOverview(selected, ambiguous, active.count { rank(it) == 2 }, active.count { it.trustedContact.isBlank() }, active.count { rank(it) == 0 }, active.count { rank(it) == 1 }, active.count { it.place.isBlank() })
}

/** Search only display title, place and type/status; private contact details and notes are excluded. */
internal data class SafetyPlanPage(val plans: List<SafetyPlan>, val total: Int, val page: Int, val pages: Int)
internal fun safetyPlanPage(plans: List<SafetyPlan>, query: String, requestedPage: Int, pageSize: Int = 30): SafetyPlanPage {
    val matcher = LocalTextQuery(query)
    val size = pageSize.coerceIn(1, 100)
    // Resolve identities before filtering so a search cannot conceal a conflicting row.
    val matched = if (!matcher.valid) emptyList() else {
        val unique = plans.groupBy { it.id }.values.mapNotNull { rows ->
            rows.singleOrNull()?.takeIf { it.id.isNotBlank() }
        }
        if (matcher.matchesAll) unique else unique.filter {
            matcher.matches(sequenceOf(it.title, it.place, it.type.label, it.status.label))
        }
    }
    val pages = if (matched.isEmpty()) 1 else (matched.size - 1) / size + 1
    val page = requestedPage.coerceIn(0, pages - 1)
    return SafetyPlanPage(matched.drop(page * size).take(size), matched.size, page, pages)
}
