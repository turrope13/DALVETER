package ru.dikora.app.data.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearPackInput
import ru.dikora.app.data.gear.GearWeightLimitStatus
import ru.dikora.app.data.gear.estimateGearPack
import ru.dikora.app.data.gear.reviewGearPacking
import ru.dikora.app.ui.screens.plannerPreparationProgress

class PlannerTripPreparationScenarioTest {
    private fun item(id: String, quantity: Int = 1) = GearItem(
        id, id, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1L, 1L
    )

    private fun trip(kitIds: List<String>, checklist: List<PlannerChecklistEntry> = emptyList()) =
        PlannerPlan("trip", "Рыбалка", PlannerTripType.FISHING, 1_000L, 180, null,
            "", "", PlannerStatus.PREPARING, kitIds, checklist, emptyList(), 1L, 1L)

    @Test fun missingKitThenPackingThenComplete() {
        val stove = item("stove")
        val tent = item("tent")
        val day = GearKit("day", "Дневной", listOf("stove", "tent"), false)
        val packed = PlannerGearPreparationState(isChecked = true, isPacked = true)
        val empty = emptyMap<PlannerGearPreparationKey, PlannerGearPreparationState>()

        val blocked = assessPlannerReadiness(trip(listOf("day", "ghost")), listOf(day), listOf(stove, tent), empty)
        assertEquals(1, blocked.unresolvedKitCount)
        assertNull(blocked.percent)
        assertFalse(blocked.isPreparationComplete)
        assertEquals(1, plannerPreparationProgress(trip(listOf("day", "ghost")), listOf(day), listOf(stove, tent), empty)
            .unresolvedKitCount)

        val linked = trip(listOf("day"), listOf(
            PlannerChecklistEntry("task", "Проверить лёд", PlannerChecklistKind.TASK, true),
            PlannerChecklistEntry("item", "Аптечка", PlannerChecklistKind.REQUIRED_ITEM, true),
        ))
        val half = assessPlannerReadiness(linked, listOf(day), listOf(stove, tent), mapOf(
            PlannerGearPreparationKey("trip", "stove") to packed
        ))
        assertEquals(0, half.unresolvedKitCount)
        assertEquals(1, half.packedGear)
        assertEquals(2, half.totalGear)
        assertFalse(half.isPreparationComplete)

        val ready = assessPlannerReadiness(linked, listOf(day), listOf(stove, tent), mapOf(
            PlannerGearPreparationKey("trip", "stove") to packed,
            PlannerGearPreparationKey("trip", "tent") to packed,
        ))
        assertEquals(0, ready.unresolvedKitCount)
        assertEquals(100, ready.percent ?: -1)
        assertTrue(ready.isPreparationComplete)
        val workspace = plannerPreparationProgress(linked, listOf(day), listOf(stove, tent), mapOf(
            PlannerGearPreparationKey("trip", "stove") to packed,
            PlannerGearPreparationKey("trip", "tent") to packed,
        ))
        assertEquals(100, workspace.percent ?: -1)
        assertEquals(0, workspace.unresolvedKitCount)

        val packing = plannerTripGearSelection(linked, listOf(day), mapOf(
            PlannerGearPreparationKey("trip", "stove") to packed,
            PlannerGearPreparationKey("trip", "tent") to packed,
        ))
        assertEquals(listOf("stove", "tent"), packing.itemIds)
        assertTrue(packing.unresolvedKitIds.isEmpty())
        val ghost = plannerTripGearSelection(trip(listOf("day", "ghost")), listOf(day), empty)
        assertEquals(setOf("ghost"), ghost.unresolvedKitIds)
        val estimate = estimateGearPack(GearKit("trip:trip", "Рыбалка", ghost.itemIds, false),
            listOf(stove, tent), mapOf("stove" to GearPackInput(1, 100L), "tent" to GearPackInput(1, 200L)))!!
        assertEquals(GearWeightLimitStatus.UNKNOWN,
            reviewGearPacking(estimate, 500L, ghost.unresolvedKitIds.size)!!.limitStatus)
    }
}
