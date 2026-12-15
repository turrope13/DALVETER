package ru.dikora.app.data.armory

import java.time.LocalDate

enum class ArmoryFilter(val label: String) {
    ALL("Все"), ATTENTION("Требуют внимания"), PASSED("Дата прошла"),
    NEAR("Приближаются"), UNKNOWN("Дата неизвестна"), UNREVIEWED("Нужна сверка")
}

internal data class ArmoryOverview(val total: Int, val passed: Int, val near: Int, val unknown: Int, val unreviewed: Int)
internal fun armoryOverview(records: List<ArmoryDocument>, today: LocalDate, horizon: Int): ArmoryOverview {
    require(horizon in setOf(7,30,90))
    val statuses = records.map { armoryDocumentStatus(it,today) }
    return ArmoryOverview(records.size, statuses.count { it.deadline == ArmoryDeadline.PASSED },
        statuses.count { it.days != null && it.days in 0L..horizon.toLong() },
        statuses.count { it.deadline == ArmoryDeadline.UNKNOWN }, statuses.count { !it.reviewToday })
}
internal fun filterArmoryDocuments(records: List<ArmoryDocument>, today: LocalDate, horizon: Int, filter: ArmoryFilter): List<ArmoryDocument> {
    require(horizon in setOf(7,30,90))
    return records.filter {
        val s = armoryDocumentStatus(it,today)
        val near = s.days != null && s.days in 0L..horizon.toLong()
        when(filter) {
            ArmoryFilter.ALL -> true
            ArmoryFilter.ATTENTION -> s.deadline == ArmoryDeadline.UNKNOWN || s.deadline == ArmoryDeadline.PASSED || near || !s.reviewToday
            ArmoryFilter.PASSED -> s.deadline == ArmoryDeadline.PASSED
            ArmoryFilter.NEAR -> near
            ArmoryFilter.UNKNOWN -> s.deadline == ArmoryDeadline.UNKNOWN
            ArmoryFilter.UNREVIEWED -> !s.reviewToday
        }
    }.sortedWith(compareBy<ArmoryDocument> { it.endDate == null }.thenBy { it.endDate }.thenBy { it.id.toString() })
}
