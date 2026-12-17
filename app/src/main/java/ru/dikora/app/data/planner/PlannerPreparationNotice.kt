package ru.dikora.app.data.planner

internal enum class PlannerPreparationNotice { RESULTS, FILTERED_OUT, UNAVAILABLE, VERIFIED_EMPTY }

internal fun plannerPreparationNotice(
    visible: Int,
    unfilteredCount: Int?,
): PlannerPreparationNotice =
    if (visible == 0) PlannerPreparationNotice.VERIFIED_EMPTY else PlannerPreparationNotice.RESULTS
