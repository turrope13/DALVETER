package ru.dikora.app.data.planner

/** Explicit links from a real PLANNER ID to an existing SAFETY plan or KNOWLEDGE article ID. */
enum class PlannerTripLinkType { SAFETY_PLAN, KNOWLEDGE_ARTICLE }

data class PlannerTripLink(val planId: String, val type: PlannerTripLinkType, val targetId: String)

/** Immutable per-snapshot index: never picks an arbitrary owner or target. */
internal class TripLinkIndex(links: List<PlannerTripLink>) {
    private val byOwner = links.groupBy { it.planId to it.type }
    private val byTarget = links.groupBy { it.type to it.targetId }
    fun targets(planId: String, type: PlannerTripLinkType): Set<String> =
        byOwner[planId to type].orEmpty().mapTo(linkedSetOf()) { it.targetId }
    fun rows(planId: String, type: PlannerTripLinkType): List<PlannerTripLink> = byOwner[planId to type].orEmpty()
    fun uniqueOwner(type: PlannerTripLinkType, targetId: String): String? {
        if (targetId.isBlank()) return null
        val row = byTarget[type to targetId]?.singleOrNull() ?: return null
        if (row.planId.isBlank()) return null
        if (type == PlannerTripLinkType.SAFETY_PLAN && rows(row.planId, type).size != 1) return null
        return row.planId
    }
}

/** null means not verified; false means confirmed absence, not unsafe travel. */
internal fun confirmedSafetyLink(planId: String, links: List<PlannerTripLink>?, safetyIds: Collection<String>?): Boolean? {
    if (planId.isBlank() || links == null || safetyIds == null) return null
    // Reviewing one plan doesn't need the bidirectional indexes for every plan.
    var target: String? = null
    for (row in links) {
        if (row.planId != planId || row.type != PlannerTripLinkType.SAFETY_PLAN) continue
        if (target != null || row.targetId.isBlank()) return null
        target = row.targetId
    }
    val id = target ?: return false
    var found = false
    for (safetyId in safetyIds) {
        if (safetyId != id) continue
        if (found) return null
        found = true
    }
    return found
}

/** Guard the owner/type scope without overwriting concurrent changes to other scopes. */
internal fun updateTripLinks(before: List<PlannerTripLink>, planId: String, type: PlannerTripLinkType,
    targetId: String, linked: Boolean, expectedTargets: Set<String>?): List<PlannerTripLink>? {
    if (planId.isBlank() || targetId.isBlank() || planId.length > 120 || targetId.length > 120) return null
    val index = TripLinkIndex(before)
    if (expectedTargets != null && index.targets(planId, type) != expectedTargets) return null
    val same = before.filterNot { it.planId == planId && it.type == type && it.targetId == targetId }
    val next = if (linked) {
        val retained = if (type == PlannerTripLinkType.SAFETY_PLAN) same.filterNot { it.planId == planId && it.type == type } else same
        retained + PlannerTripLink(planId, type, targetId)
    } else same
    return next.distinct().sortedWith(compareBy(PlannerTripLink::planId, { it.type.name }, PlannerTripLink::targetId))
}
