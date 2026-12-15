package dalveter.intelligence

/** Explicit snapshot from other modules; no location collection, commands, or subscriptions. */
data class ContextSnapshot(val route: GeoRoute?=null,val position: Observation<GeoFix>?=null,val equipment: List<EquipmentReading> = emptyList(),val expedition: ExpeditionBrief?=null)
data class UnifiedReview(val geo: GeoAssessment,val equipment: List<EquipmentAdvice>,val notices: List<ReviewNotice>)
object UnifiedContextAdvisor {
    fun review(snapshot: ContextSnapshot,now: Long,profile: PlanningProfile=PlanningProfile(),geoPolicy: GeoPolicy=GeoPolicy()): UnifiedReview {
        require(now>=0)
        val geo=GeoAdvisor.assess(snapshot.route,snapshot.position,now,geoPolicy)
        val equipment=EquipmentAdvisor.advise(snapshot.equipment,now,profile)
        val notices=mutableListOf(GeoAdvisor.notice(geo))
        notices+=equipment.map { ReviewNotice("equipment:${it.deviceId}",if(it.checkRequired) ReviewPriority.VERIFY else ReviewPriority.INFORMATION,it.message) }
        val expedition=snapshot.expedition
        if(expedition==null) notices+=ReviewNotice("expedition:missing",ReviewPriority.VERIFY,"Сводка экспедиции не передана.")
        else {
            require(expedition.notices.size<=3000 && expedition.notices.map { it.key }.distinct().size==expedition.notices.size)
            notices+=expedition.notices.map { it.copy(key="expedition:${it.key}") }
        }
        return UnifiedReview(geo,equipment,notices.sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key}))
    }
}
