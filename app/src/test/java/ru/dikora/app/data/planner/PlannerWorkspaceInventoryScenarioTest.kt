package ru.dikora.app.data.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.ui.screens.PlannerPreparationIndex
import ru.dikora.app.ui.screens.PlannerWorkspaceSection
import ru.dikora.app.ui.screens.plannerWorkspacePlans

class PlannerWorkspaceInventoryScenarioTest {
    private fun item(id: String) = GearItem(
        id, id, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L
    )

    private fun trip(id: String, status: PlannerStatus, startsAt: Long, kitIds: List<String>) =
        PlannerPlan(id, id, PlannerTripType.FISHING, startsAt, 180, null,
            "", "", status, kitIds, emptyList(), emptyList(), 1L, 1L)

    @Test fun everyWorkspaceSectionKeepsUnresolvedKitsOutOfPercent() {
        val stove = item("stove")
        val day = GearKit("day", "Дневной", listOf("stove"), false)
        val now = 10_000L
        val preparing = trip("prep", PlannerStatus.PREPARING, now + 1_000, listOf("day", "ghost"))
        val current = trip("now", PlannerStatus.IN_PROGRESS, now - 1_000, listOf("day", "ghost"))
        val done = trip("done", PlannerStatus.COMPLETED, now - 5_000, listOf("ghost"))
        val cancelled = trip("stop", PlannerStatus.CANCELLED, now - 5_000, listOf("ghost"))
        val plans = listOf(preparing, current, done, cancelled)
        val index = PlannerPreparationIndex(listOf(day), listOf(stove), emptyMap())
        val progressMap = plans.associate { it.id to index.progress(it) }
        progressMap.values.forEach { progress ->
            assertTrue(progress.unresolvedKitCount > 0)
            assertNull(progress.percent)
            assertTrue(progress.hasIncomplete)
        }
        PlannerWorkspaceSection.entries.forEach { section ->
            val visible = plannerWorkspacePlans(
                plans, section, now, setOf("done"), progressMap, true
            )
            val ids = visible.map { it.id }.toSet()
            when (section) {
                PlannerWorkspaceSection.UPCOMING -> assertEquals(setOf("prep", "now"), ids)
                PlannerWorkspaceSection.ALL, PlannerWorkspaceSection.CALENDAR ->
                    assertEquals(setOf("prep", "now", "done", "stop"), ids)
                PlannerWorkspaceSection.PREPARATION -> assertEquals(setOf("prep", "now"), ids)
                PlannerWorkspaceSection.COMPLETED -> assertEquals(setOf("done"), ids)
                PlannerWorkspaceSection.CANCELLED -> assertEquals(setOf("stop"), ids)
                PlannerWorkspaceSection.FAVORITES -> assertEquals(setOf("done"), ids)
            }
            visible.forEach { plan ->
                assertTrue(progressMap.getValue(plan.id).unresolvedKitCount > 0)
                assertEquals(setOf("ghost"), plannerTripGearSelection(plan, listOf(day), emptyMap()).unresolvedKitIds)
            }
        }
        assertTrue(
            plannerWorkspacePlans(plans, PlannerWorkspaceSection.FAVORITES, now, null, progressMap, true).isEmpty()
        )
        assertEquals("Дневной", index.kit("day")?.name)
        assertNull(index.kit("ghost"))
        val twinsIndex = PlannerPreparationIndex(listOf(day, day), listOf(stove), emptyMap())
        assertNull(twinsIndex.kit("day"))
        val twins = twinsIndex.progress(trip("twin", PlannerStatus.PLANNED, now + 1_000, listOf("day")))
        assertEquals(1, twins.unresolvedKitCount)
        assertNull(twins.percent)
    }
}
