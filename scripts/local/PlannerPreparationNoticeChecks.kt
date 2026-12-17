package ru.dikora.app.data.planner

fun main() {
    val cases = listOf(
        Triple(0, 3, PlannerPreparationNotice.FILTERED_OUT),
        Triple(0, null, PlannerPreparationNotice.UNAVAILABLE),
        Triple(2, null, PlannerPreparationNotice.UNAVAILABLE),
        Triple(0, 0, PlannerPreparationNotice.VERIFIED_EMPTY),
        Triple(1, 3, PlannerPreparationNotice.RESULTS),
    )
    for ((visible, count, expected) in cases) {
        val actual = plannerPreparationNotice(visible, count)
        check(actual == expected) { "visible=$visible global=$count: expected $expected but saw $actual" }
        println("PASS: visible=$visible global=$count returns $expected")
    }
}
