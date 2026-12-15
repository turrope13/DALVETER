package ru.dikora.app.data.core
import ru.dikora.app.data.planner.PlannerPlan

data class PlannerJournalIntegrity(val links: Long, val missingOutings: Long?, val ambiguousOutings: Long?, val repeatedReferences: Long, val invalidReferences: Long, val ambiguousPlanIds: Int, val sharedOutings: Int) {
    val needsAttention: Boolean get() = (missingOutings ?: 0) > 0 || (ambiguousOutings ?: 0) > 0 || repeatedReferences > 0 || invalidReferences > 0 || ambiguousPlanIds > 0 || sharedOutings > 0
}
/** Read-only; missing source is unknown, duplicate or blank owner IDs are never silently merged. */
fun inspectPlannerJournalLinks(plans: List<PlannerPlan>, outingIds: Collection<String>?): PlannerJournalIntegrity {
    val owners = plans.groupingBy { it.id }.eachCount()
    val targets = outingIds?.filter(String::isNotBlank)?.groupingBy { it }?.eachCount()
    var links = 0L; var missing = 0L; var ambiguous = 0L; var repeated = 0L; var invalid = 0L
    val references = mutableMapOf<String, MutableSet<String>>()
    for (plan in plans) {
        val ids = plan.linkedOutingIds.distinct()
        repeated += plan.linkedOutingIds.size - ids.size
        links += ids.size
        for (id in ids) {
            if (plan.id.isBlank() || id.isBlank()) invalid++
            if (targets != null && id.isNotBlank()) {
                when (targets[id] ?: 0) { 0 -> missing++; 1 -> Unit; else -> ambiguous++ }
            }
            if (id.isNotBlank() && plan.id.isNotBlank() && owners[plan.id] == 1) references.getOrPut(id) { hashSetOf() }.add(plan.id)
        }
    }
    return PlannerJournalIntegrity(links, targets?.let { missing }, targets?.let { ambiguous }, repeated, invalid,
        owners.count { (id, count) -> id.isBlank() || count > 1 }, references.count { it.value.size > 1 })
}
