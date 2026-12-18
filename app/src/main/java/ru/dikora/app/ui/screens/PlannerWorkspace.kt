package ru.dikora.app.ui.screens

import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerGearPreparationKey
import ru.dikora.app.data.planner.PlannerGearPreparationState
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.core.LocalTextQuery
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.gearTripReviewDate
import ru.dikora.app.data.planner.visiblePlannerOutings
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.uniqueGearKitsById
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

enum class PlannerWorkspaceSection(val label: String) {
    UPCOMING("Текущие и ближайшие"),
    ALL("Все планы"),
    CALENDAR("Календарь"),
    PREPARATION("Подготовка"),
    COMPLETED("Завершённые"),
    CANCELLED("Отменённые"),
    FAVORITES("Избранное")
}

internal fun plannerVisibleInUpcomingWorkspace(plan: PlannerPlan, now: Long): Boolean =
    when (plan.status) {
        PlannerStatus.IN_PROGRESS -> true
        PlannerStatus.COMPLETED, PlannerStatus.CANCELLED -> false
        else -> plan.startsAt >= now
    }

internal enum class PlannerPlanSort(val label: String) {
    DATE("По дате"), TITLE("По названию"), UPDATED("По изменению")
}

internal enum class PlannerPeriod(val label: String) {
    ANY("Любой период"), TODAY("Сегодня"), NEXT_7_DAYS("7 дней"), NEXT_30_DAYS("30 дней"), THIS_MONTH("Этот месяц"), PAST("Прошедшие")
}

internal data class PlannerPreparationProgress(
    val completedTasks: Int,
    val totalTasks: Int,
    val completedRequiredItems: Int,
    val totalRequiredItems: Int,
    val checkedGear: Int,
    val packedGear: Int,
    val selectedGear: Int,
    val missingGearCount: Int = 0,
    val unresolvedKitCount: Int = 0,
    val invalidChecklistCount: Int = 0,
    val repairGearCount: Int = 0,
    val dateReviewGearCount: Int = 0,
    val wornGearCount: Int = 0
) {
    val completedWork: Int get() = completedTasks + completedRequiredItems + checkedGear + packedGear
    val totalWork: Int get() = totalTasks + totalRequiredItems + selectedGear * 2
    val fraction: Float get() = if (totalWork == 0 || unresolvedKitCount > 0 || invalidChecklistCount > 0) 0f else (completedWork.toFloat() / totalWork).coerceIn(0f, 1f)
    val percent: Int? get() = if (totalWork == 0 || unresolvedKitCount > 0 || invalidChecklistCount > 0) null
        else (completedWork.toLong() * 100 / totalWork).toInt().coerceIn(0, 100)
    val hasIncomplete: Boolean get() = completedWork < totalWork || missingGearCount > 0 ||
        unresolvedKitCount > 0 || invalidChecklistCount > 0 ||
        repairGearCount > 0 || dateReviewGearCount > 0 || wornGearCount > 0
}

/** Only fully evaluable plans contribute; unknown and empty checklists are not zero or 100%. */
internal fun averagePlannerPreparationProgress(progress: List<PlannerPreparationProgress>): Int? =
    progress.mapNotNull { it.percent }.takeIf { it.isNotEmpty() }?.average()?.toInt()

/** Immutable, per-read index. Duplicate catalog IDs remain ambiguous even when rows match. */
internal class PlannerPreparationIndex(kits: List<GearKit>, items: List<GearItem>,
    states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: LocalDate = LocalDate.now(zone)) {
    private val kitById = uniqueGearKitsById(kits)

    fun kit(id: String): GearKit? = kitById[id]
    private val stocked = items.groupBy { it.id }.mapNotNull { (id, rows) ->
        rows.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity > 0 }?.let { id to it }
    }.toMap()
    private val marksByPlan = states.entries.groupBy { it.key.planId }.mapValues { (_, entries) ->
        entries.associate { it.key.gearItemId to it.value }
    }

    fun progress(plan: PlannerPlan): PlannerPreparationProgress {
        val validChecklist = plan.checklist.groupBy { it.id }.values.mapNotNull { rows ->
            rows.singleOrNull()?.takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
        }
        val checklistTasks = validChecklist.filter { it.kind == PlannerChecklistKind.TASK }
        val requiredItems = validChecklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
        val kitIds = plan.gearKitIds.toSet()
        val marks = marksByPlan[plan.id].orEmpty()
        val selected = kitIds.flatMap { kitById[it]?.itemIds.orEmpty() }.toSet() + marks.filterValues { it.isSelected }.keys
        val available = selected.filter { it in stocked }
        val plannedEnd = gearTripReviewDate(plan.startsAt, plan.durationMinutes, zone)
        val reviewThrough = maxOf(today, plannedEnd ?: today)
        return PlannerPreparationProgress(
            completedTasks = checklistTasks.count { it.isCompleted }, totalTasks = checklistTasks.size,
            completedRequiredItems = requiredItems.count { it.isCompleted }, totalRequiredItems = requiredItems.size,
            checkedGear = available.count { marks[it]?.isChecked == true },
            packedGear = available.count { marks[it]?.isPacked == true }, selectedGear = selected.size,
            missingGearCount = selected.size - available.size,
            unresolvedKitCount = kitIds.count { it !in kitById },
            invalidChecklistCount = plan.checklist.size - validChecklist.size,
            repairGearCount = available.count { stocked.getValue(it).condition == GearCondition.REPAIR },
            wornGearCount = available.count { stocked.getValue(it).condition == GearCondition.WORN },
            dateReviewGearCount = available.count { id ->
                val care = stocked.getValue(id).care
                care.expiresOn?.let { it <= reviewThrough } == true ||
                    care.serviceOn?.let { it <= reviewThrough } == true
            }
        )
    }
}

internal fun plannerPreparationProgress(plan: PlannerPlan, kits: List<GearKit>, items: List<GearItem>,
    states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>): PlannerPreparationProgress =
    PlannerPreparationIndex(kits, items, states).progress(plan)

internal fun plannerMatchesPeriod(plan: PlannerPlan, period: PlannerPeriod, today: LocalDate, zoneId: ZoneId): Boolean {
    val day = Instant.ofEpochMilli(plan.startsAt).atZone(zoneId).toLocalDate()
    return when (period) {
        PlannerPeriod.ANY -> true
        PlannerPeriod.TODAY -> day == today
        PlannerPeriod.NEXT_7_DAYS -> day >= today && day <= today.plusDays(6)
        PlannerPeriod.NEXT_30_DAYS -> day >= today && day <= today.plusDays(29)
        PlannerPeriod.THIS_MONTH -> YearMonth.from(day) == YearMonth.from(today)
        PlannerPeriod.PAST -> day < today
    }
}

internal fun plannerMatchesQuery(plan: PlannerPlan, placeName: String?, query: String): Boolean {
    return LocalTextQuery(query).matches(sequenceOf(plan.title, placeName.orEmpty(), plan.notes, plan.goals))
}

internal fun plannerFactualOutingCount(plan: PlannerPlan, liveOutings: List<PlannerOutingSummary>): Int =
    visiblePlannerOutings(plan, liveOutings).distinctBy { it.id }.size

/** Same kit inventory and section rules for list, calendar, favorites, and preparation. */
internal fun plannerWorkspacePlans(
    plans: List<PlannerPlan>,
    section: PlannerWorkspaceSection,
    now: Long,
    favoritePlanIds: Set<String>?,
    progressByPlanId: Map<String, PlannerPreparationProgress>,
    preparationDataAvailable: Boolean,
): List<PlannerPlan> = when (section) {
    PlannerWorkspaceSection.UPCOMING -> plans.filter { plannerVisibleInUpcomingWorkspace(it, now) }
    PlannerWorkspaceSection.ALL, PlannerWorkspaceSection.CALENDAR -> plans
    PlannerWorkspaceSection.PREPARATION -> plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            (if (preparationDataAvailable) progressByPlanId[plan.id]?.hasIncomplete != false else true)
    }
    PlannerWorkspaceSection.COMPLETED -> plans.filter { it.status == PlannerStatus.COMPLETED }
    PlannerWorkspaceSection.CANCELLED -> plans.filter { it.status == PlannerStatus.CANCELLED }
    PlannerWorkspaceSection.FAVORITES -> favoritePlanIds?.let { ids -> plans.filter { it.id in ids } }.orEmpty()
}
