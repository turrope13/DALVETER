package dalveter.intelligence

/** Explicit, local scenario review. No alarms, network, location tracking or background execution. */
enum class ScenarioPhase { PREPARATION, ACTIVE, RETURN, CLOSED }
data class ScenarioState(val phase: ScenarioPhase = ScenarioPhase.PREPARATION, val updatedAt: Long = 0) {
    init { require(updatedAt in 0..253402300799L) }
    fun advance(next: ScenarioPhase, now: Long): ScenarioState {
        require(now >= updatedAt && next.ordinal == phase.ordinal + 1)
        return ScenarioState(next, now)
    }
}
data class NoticeDelta(val added: List<ReviewNotice>, val changed: List<ReviewNotice>, val resolved: List<String>, val unchanged: List<ReviewNotice>)
object NoticeComparison {
    fun compare(previous: List<ReviewNotice>, current: List<ReviewNotice>): NoticeDelta {
        require(previous.size <= 3000 && current.size <= 3000)
        require(previous.map { it.key }.distinct().size == previous.size && current.map { it.key }.distinct().size == current.size)
        val before = previous.associateBy { it.key }; val after = current.associateBy { it.key }
        return NoticeDelta(current.filter { it.key !in before }, current.filter { it.key in before && before[it.key] != it }, before.keys.filter { it !in after }.sorted(), current.filter { before[it.key] == it })
    }
}
data class ReviewTiming(val nextReviewEpochSeconds: Long?, val due: Boolean, val explanation: String)
object ReviewCadence {
    fun inspect(state: ScenarioState, lastReview: Long?, now: Long, intervalSeconds: Long): ReviewTiming {
        require(now in state.updatedAt..253402300799L && intervalSeconds in 60..604800 && (lastReview == null || lastReview in 0..now))
        if (state.phase == ScenarioPhase.CLOSED) return ReviewTiming(null,false,"Сценарий закрыт; расписание проверок отключено.")
        val next = if (lastReview == null) now else (lastReview + intervalSeconds).coerceAtMost(253402300799L)
        return ReviewTiming(next,now >= next,"Локальная проверка по запросу; системные уведомления не запланированы.")
    }
}
/** User-driven preparation, with both original and revised plans visible. */
data class ResourceDifference(val id: String, val baseline: ResourceProjection?, val alternative: ResourceProjection?, val balanceDelta: Double?)
object PlanComparison {
    fun resources(baseline: List<ResourceProjection>, alternative: List<ResourceProjection>): List<ResourceDifference> {
        require(baseline.size <= 200 && alternative.size <= 200 && baseline.map { it.id }.distinct().size == baseline.size && alternative.map { it.id }.distinct().size == alternative.size)
        val a = baseline.associateBy { it.id }; val b = alternative.associateBy { it.id }
        return (a.keys + b.keys).sorted().map { id ->
            val old = a[id]; val new = b[id]
            require(old == null || new == null || old.unit == new.unit)
            val x = old?.balance; val y = new?.balance
            require(listOfNotNull(x,y).all { it.isFinite() })
            ResourceDifference(id,old,new,if(x != null && y != null) (y-x).also { require(it.isFinite()) } else null)
        }
    }
}
