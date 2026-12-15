package dalveter.intelligence

enum class ReviewPriority { CHECK_NOW, VERIFY, INFORMATION }
data class ReviewNotice(val key: String, val priority: ReviewPriority, val message: String)
data class ExpeditionBrief(val notices: List<ReviewNotice>, val resourceProjections: List<ResourceProjection>, val energy: EnergyPlan?, val checkpoints: List<CheckpointNotice>)
/** Presentation-neutral adapter. No overall risk score or safety certification. */
object ExpeditionAdvisor {
    fun brief(trip: Trip, context: FieldContext, pack: PackList, resources: List<ResourceBudget>, energy: EnergyPlan?, checkpoints: List<Checkpoint>, now: Long, maxAgeSeconds: Long, dueWindowSeconds: Long, batteryReviewPercent: Int): ExpeditionBrief {
        require(batteryReviewPercent in 0..100)
        val observations = ContextAdvisor.inspect(context, now, maxAgeSeconds)
        val projections = ResourcePlanner.project(resources,trip.people,trip.hours)
        val cp = CheckpointPlanner.inspect(checkpoints,now,dueWindowSeconds)
        val notices = mutableListOf<ReviewNotice>()
        observations.forEach { n ->
            val priority = when {
                n.freshness != Freshness.FRESH -> ReviewPriority.VERIFY
                n.key == "map" && context.offlineMap?.value == false -> ReviewPriority.CHECK_NOW
                n.key == "contact" && context.contactPlan?.value == false -> ReviewPriority.CHECK_NOW
                n.key == "battery" && (context.batteryPercent?.value ?: 101) <= batteryReviewPercent -> ReviewPriority.CHECK_NOW
                else -> ReviewPriority.INFORMATION
            }
            notices += ReviewNotice("context:${n.key}",priority,n.message)
        }
        val packed = pack.summary()
        if (packed.missingRequired.isNotEmpty()) notices += ReviewNotice("pack:missing",ReviewPriority.CHECK_NOW,"Отсутствуют обязательные вещи: ${packed.missingRequired.size}.")
        if (packed.unknownRequired.isNotEmpty()) notices += ReviewNotice("pack:unknown",ReviewPriority.VERIFY,"Не проверены обязательные вещи: ${packed.unknownRequired.size}.")
        projections.forEach { r -> if (r.state != BudgetState.MEETS_INPUT_PLAN) notices += ReviewNotice("resource:${r.id}", if (r.state == BudgetState.SHORTFALL) ReviewPriority.CHECK_NOW else ReviewPriority.VERIFY,"Ресурс: ${if (r.state == BudgetState.SHORTFALL) "дефицит по введённому плану" else "недостаточно исходных данных"}.") }
        if (energy != null && energy.state != BudgetState.MEETS_INPUT_PLAN) notices += ReviewNotice("energy", if (energy.state == BudgetState.SHORTFALL) ReviewPriority.CHECK_NOW else ReviewPriority.VERIFY,"Перепроверьте расчёт питания устройств.")
        cp.forEach { c -> if (c.state in setOf(CheckpointState.DUE,CheckpointState.OVERDUE,CheckpointState.INVALID_TIME)) notices += ReviewNotice("checkpoint:${c.id}", if (c.state == CheckpointState.OVERDUE) ReviewPriority.CHECK_NOW else ReviewPriority.VERIFY,"Проверьте контрольную отметку; модуль не отправляет уведомления или SOS.") }
        // Explicit trip flags are separate user statements, not substituted with observations.
        if (trip.offlineMap != true) notices += ReviewNotice("trip:map",ReviewPriority.VERIFY,"Офлайн-карта не подтверждена в плане похода.")
        if (trip.contactPlan != true) notices += ReviewNotice("trip:contact",ReviewPriority.VERIFY,"План связи не подтверждён в плане похода.")
        if (trip.backupPower != true) notices += ReviewNotice("trip:power",ReviewPriority.VERIFY,"Резервное питание не подтверждено в плане похода.")
        notices += ReviewNotice("limits",ReviewPriority.INFORMATION,"Сводка основана на введённых данных и не подтверждает безопасность маршрута.")
        return ExpeditionBrief(notices.sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key}),projections,energy,cp)
    }
}
