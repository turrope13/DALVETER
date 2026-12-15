package ru.dikora.app.data.map

/** Null owner source means unknown, not an empty library. Multiple plans may use one route. */
data class RouteLinkReview(
    val links: Int,
    val missingRoutes: Int,
    val ambiguousRoutes: Int,
    val missingPlans: Int?,
    val ambiguousPlans: Int?,
    val sharedRoutes: Int,
    val invalidLinks: Int
) {
    val needsAttention: Boolean get() = missingRoutes > 0 || ambiguousRoutes > 0 ||
        (missingPlans ?: 0) > 0 || (ambiguousPlans ?: 0) > 0 || invalidLinks > 0
}

fun reviewRouteLinks(links: Map<String, String>, routeIds: Collection<String>, planIds: Collection<String>?): RouteLinkReview {
    val routes = routeIds.filter(String::isNotBlank).groupingBy { it }.eachCount()
    val plans = planIds?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    val valid = links.filter { (owner, target) -> owner.isNotBlank() && target.isNotBlank() }
    return RouteLinkReview(links.size,
        valid.count { routes[it.value] == null },
        valid.count { (routes[it.value] ?: 0) > 1 },
        plans?.let { counts -> valid.count { counts[it.key] == null } },
        plans?.let { counts -> valid.count { (counts[it.key] ?: 0) > 1 } },
        valid.values.groupingBy { it }.eachCount().count { (id, count) -> count > 1 && routes[id] == 1 },
        links.size - valid.size)
}

/** Only a known missing endpoint may be repaired. Unreadable/ambiguous sources never authorize deletion. */
enum class RouteLinkRepairReason(val label: String) {
    MISSING_ROUTE("Маршрут отсутствует"), MISSING_PLAN("Экспедиция отсутствует"), BOTH_MISSING("Обе записи отсутствуют")
}
data class RouteLinkRepairCandidate(val planId: String, val routeId: String, val reason: RouteLinkRepairReason)

fun routeLinkRepairCandidates(links: Map<String, String>, routeIds: Collection<String>,
    planIds: Collection<String>?): List<RouteLinkRepairCandidate> {
    if (planIds == null || planIds.any(String::isBlank) || routeIds.any(String::isBlank)) return emptyList()
    val routes = routeIds.groupingBy { it }.eachCount()
    val plans = planIds.groupingBy { it }.eachCount()
    return links.mapNotNull { (plan, route) ->
        if (plan.isBlank() || route.isBlank()) return@mapNotNull null
        val p = plans[plan] ?: 0
        val r = routes[route] ?: 0
        if (p > 1 || r > 1) return@mapNotNull null
        val reason = when {
            p == 0 && r == 0 -> RouteLinkRepairReason.BOTH_MISSING
            p == 0 -> RouteLinkRepairReason.MISSING_PLAN
            r == 0 -> RouteLinkRepairReason.MISSING_ROUTE
            else -> return@mapNotNull null
        }
        RouteLinkRepairCandidate(plan, route, reason)
    }.sortedWith(compareBy({ it.planId }, { it.routeId }))
}

/** Compare exact link and reason at commit time, never delete an updated or recovered link. */
fun canRepairRouteLink(expected: RouteLinkRepairCandidate, links: Map<String, String>,
    routeIds: Collection<String>, planIds: Collection<String>?): Boolean =
    links[expected.planId] == expected.routeId &&
        expected in routeLinkRepairCandidates(mapOf(expected.planId to expected.routeId), routeIds, planIds)
