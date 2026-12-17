package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import ru.dikora.app.data.gear.GearCare
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.plannerPreparationProgress
import ru.dikora.app.ui.screens.averagePlannerPreparationProgress
import ru.dikora.app.ui.screens.PlannerPreparationProgress
import ru.dikora.app.ui.screens.PlannerPreparationIndex

class PlannerPreparationIntegrityTest {
    private val plan = PlannerPlan("p", "Выезд", PlannerTripType.REST, 1000L, 60, null,
        "", "", PlannerStatus.PREPARING, listOf("kit"), emptyList(), emptyList(), 1L, 1L)

    @Test fun markedSharedKitItemWithOverdueCareKeepsThePlanInPreparation() {
        val packed = PlannerGearPreparationState(isChecked = true, isPacked = true)
        val maintenance = LocalDate.of(1970, 1, 1)
        val shared = GearItem("a", "Аптечка", GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L,
            GearCare(expiresOn = maintenance, serviceOn = maintenance))
        val kits = listOf(GearKit("kit", "Дневной комплект", listOf("a"), false),
            GearKit("overnight", "Ночёвка", listOf("a"), false))
        val progress = plannerPreparationProgress(plan.copy(gearKitIds = listOf("kit", "overnight")),
            kits, listOf(shared), mapOf(PlannerGearPreparationKey("p", "a") to packed))
        assertEquals(1, progress.selectedGear)
        assertEquals(1, progress.packedGear)
        assertEquals(100, progress.percent)
        assertEquals(1, progress.dateReviewGearCount)
        assertTrue("A packed/checked item with recorded overdue care still requires attention", progress.hasIncomplete)
    }


    @Test fun dueOnLastDayCountsButLaterCareAndUnselectedKitDoNot() {
        val today = LocalDate.of(2026, 12, 17)
        val lastDay = today.plusDays(2)
        val zone = ZoneOffset.UTC
        val trip = plan.copy(startsAt = today.plusDays(1).atTime(23, 59).toInstant(zone).toEpochMilli(),
            durationMinutes = 1)
        val item = GearItem("a", "Аптечка", GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L,
            GearCare(expiresOn = lastDay.plusDays(1), serviceOn = lastDay))
        val unused = item.copy(id = "not-selected", care = GearCare(expiresOn = today.minusDays(1)))
        val kits = listOf(GearKit("kit", "Ночной комплект", listOf("a"), false),
            GearKit("other", "Не выбран", listOf(unused.id), false))
        val states = mapOf(PlannerGearPreparationKey("p", "a") to
            PlannerGearPreparationState(isChecked = true, isPacked = true))
        val edge = PlannerPreparationIndex(kits, listOf(item, unused), states, zone, today).progress(trip)
        assertEquals(1, edge.dateReviewGearCount)
        assertTrue(edge.hasIncomplete)
        assertEquals(100, edge.percent)

        val later = PlannerPreparationIndex(kits, listOf(item.copy(care = item.care.copy(serviceOn = lastDay.plusDays(1))),
            unused), states, zone, today).progress(trip)
        assertEquals(0, later.dateReviewGearCount)
        assertFalse(later.hasIncomplete)
        assertEquals(100, later.percent)
    }

    @Test fun activePastTripStillFlagsDatesReachedToday() {
        val today = LocalDate.of(2026, 12, 17)
        val zone = ZoneOffset.UTC
        val started = plan.copy(startsAt = today.minusDays(2).atStartOfDay().toInstant(zone).toEpochMilli(),
            status = PlannerStatus.IN_PROGRESS)
        val item = GearItem("a", "Аптечка", GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L,
            GearCare(expiresOn = today))
        val states = mapOf(PlannerGearPreparationKey("p", "a") to
            PlannerGearPreparationState(isSelected = true, isChecked = true, isPacked = true))
        val review = PlannerPreparationIndex(emptyList(), listOf(item), states, zone, today)
            .progress(started.copy(gearKitIds = emptyList()))
        assertEquals(1, review.dateReviewGearCount)
        assertEquals(100, review.percent)
        assertTrue(review.hasIncomplete)
    }

    @Test fun markedWornGearKeepsTripInPreparationWithoutChangingProgress() {
        val gear = GearItem("a", "Палатка", GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, GearCondition.WORN, null, 1, "", "", 1L, 1L)
        val extra = gear.copy(id = "unselected")
        val trip = plan.copy(gearKitIds = listOf("kit", "overnight"))
        val kits = listOf(GearKit("kit", "Дневной комплект", listOf("a"), false),
            GearKit("overnight", "Ночёвка", listOf("a"), false))
        val state = PlannerGearPreparationState(isSelected = true, isChecked = true, isPacked = true)
        val marks = mapOf(PlannerGearPreparationKey(plan.id, gear.id) to state)
        val worn = plannerPreparationProgress(trip, kits, listOf(gear, extra), marks)
        assertEquals(1, worn.selectedGear)
        assertEquals(1, worn.checkedGear)
        assertEquals(1, worn.packedGear)
        assertEquals(100, worn.percent)
        assertTrue("The Preparation filter must keep a trip with worn gear", worn.hasIncomplete)
        val good = plannerPreparationProgress(trip, kits, listOf(gear.copy(condition = GearCondition.GOOD), extra), marks)
        assertEquals(100, good.percent)
        assertFalse("Unselected worn gear must not keep another trip outstanding", good.hasIncomplete)
    }

    @Test fun missingKitCannotMarkPreparationComplete() {
        val result = plannerPreparationProgress(plan, emptyList(), emptyList(), emptyMap())
        assertEquals(1, result.unresolvedKitCount)
        assertNull(result.percent)
        assertTrue(result.hasIncomplete)
    }

    @Test fun missingItemsRemainInDenominatorEvenWithOldPackedFlags() {
        val key = PlannerGearPreparationKey("p", "a")
        val result = plannerPreparationProgress(plan, listOf(GearKit("kit", "K", listOf("a"), false)),
            emptyList(), mapOf(key to PlannerGearPreparationState(isChecked = true, isPacked = true)))
        assertEquals(1, result.selectedGear)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.packedGear)
        assertEquals(0, result.checkedGear)
        assertTrue(result.hasIncomplete)
    }

    @Test fun invalidChecklistIsExcludedFromWorkspaceAverage() {
        val task = PlannerChecklistEntry("same", "Проверка", PlannerChecklistKind.TASK, true)
        val valid = PlannerChecklistEntry("valid", "Аптечка", PlannerChecklistKind.REQUIRED_ITEM, true)
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList(),
            checklist = listOf(task, task, valid)), emptyList(), emptyList(), emptyMap())
        assertEquals(2, result.invalidChecklistCount)
        assertNull(result.percent)
        assertEquals(0f, result.fraction, 0f)
        assertTrue(result.hasIncomplete)
        assertNull(averagePlannerPreparationProgress(listOf(result)))
    }

    @Test fun zeroStockGearCannotCountAsPrepared() {
        val item = ru.dikora.app.data.gear.GearItem("a", "Предмет",
            ru.dikora.app.data.gear.GearCategory.CAMPING, ru.dikora.app.data.gear.GearDirection.UNIVERSAL,
            null, null, null, null, ru.dikora.app.data.gear.GearCondition.GOOD,
            null, 0, "", "", 1L, 1L)
        val states = mapOf(PlannerGearPreparationKey("p", "a") to
            PlannerGearPreparationState(isChecked = true, isPacked = true))
        val kits = listOf(GearKit("kit", "K", listOf("a"), false))
        val result = plannerPreparationProgress(plan, kits, listOf(item), states)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.packedGear)
        assertEquals(0, result.checkedGear)
        assertEquals(0, result.percent)
        assertTrue(result.hasIncomplete)
        val stocked = plannerPreparationProgress(plan, kits, listOf(item.copy(quantity = 1)), states)
        assertEquals(100, stocked.percent)
    }

    @Test fun emptyPreparationHasNoPercentage() {
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList()), emptyList(), emptyList(), emptyMap())
        assertNull(result.percent)
        assertFalse(result.hasIncomplete)
    }

    @Test fun averageExcludesUnknownAndEmptyPlans() {
        val complete = PlannerPreparationProgress(1, 1, 0, 0, 0, 0, 0)
        val half = PlannerPreparationProgress(0, 0, 0, 0, 0, 1, 1)
        val unknown = complete.copy(unresolvedKitCount = 1)
        val empty = PlannerPreparationProgress(0, 0, 0, 0, 0, 0, 0)
        assertEquals(50, half.percent)
        assertEquals(75, averagePlannerPreparationProgress(listOf(complete, half, unknown, empty)))
        assertNull(averagePlannerPreparationProgress(listOf(unknown, empty)))
    }

    @Test fun explicitlySelectedMissingItemIsNotSilentlyDropped() {
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList()), emptyList(), emptyList(),
            mapOf(PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isSelected = true)))
        assertEquals(1, result.selectedGear)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.percent)
    }
}
