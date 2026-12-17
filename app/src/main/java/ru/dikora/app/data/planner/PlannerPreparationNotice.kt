package ru.dikora.app.data.planner

internal enum class PlannerPreparationNotice { RESULTS, FILTERED_OUT, UNAVAILABLE, VERIFIED_EMPTY }

internal fun plannerPreparationNotice(
    visible: Int,
    unfilteredCount: Int?,
): PlannerPreparationNotice =
    when {
        unfilteredCount == null -> PlannerPreparationNotice.UNAVAILABLE
        visible > 0 -> PlannerPreparationNotice.RESULTS
        unfilteredCount > 0 -> PlannerPreparationNotice.FILTERED_OUT
        else -> PlannerPreparationNotice.VERIFIED_EMPTY
    }
