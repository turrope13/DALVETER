package ru.dikora.app.data.planner

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit

class PlannerReadinessTest {
    private fun plan(checklist: List<PlannerChecklistEntry> = emptyList()) =
        PlannerPlan("p", "Выезд", PlannerTripType.FISHING, 1000L, 60, null,
            "", "", PlannerStatus.PREPARING, emptyList(), checklist, emptyList(), 1L, 1L)

    @Test
    fun referencesPreserveMissingItemsAndRejectAmbiguousKits() {
        val p = plan().copy(gearKitIds = listOf("valid", "missing", "ambiguous"))
        val refs = resolvePlannerGearReferences(p, listOf(
            GearKit("valid", "V", listOf("a", "missing-item", "duplicate"), false),
            GearKit("ambiguous", "A", listOf("b"), false),
            GearKit("ambiguous", "B", listOf("c"), false)
        ), listOf("a", "duplicate", "duplicate", ""))
        assertEquals(setOf("a", "missing-item", "duplicate"), refs.expectedIds)
        assertEquals(setOf("a"), refs.availableIds)
        assertEquals(setOf("missing", "ambiguous"), refs.unresolvedKitIds)
    }

    @Test
    fun invalidChecklistCannotAppearComplete() {
        val valid = PlannerChecklistEntry("valid", "Аптечка", PlannerChecklistKind.REQUIRED_ITEM, true)
        val duplicate = PlannerChecklistEntry("duplicate", "Задача", PlannerChecklistKind.TASK, true)
        val blank = PlannerChecklistEntry("", "Проверка", PlannerChecklistKind.TASK, true)
        val result = assessPlannerReadiness(plan(listOf(valid, duplicate, duplicate, blank)),
            emptySet(), emptySet(), emptyMap())
        assertEquals(3, result.invalidChecklistCount)
        assertEquals(1, result.completed)
        assertNull(result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun emptyPlanHasNoReadinessPercentage() {
        val result = assessPlannerReadiness(plan(), emptySet(), emptySet(), emptyMap())
        assertNull(result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun missingGearCannotBeCountedAsPacked() {
        val result = assessPlannerReadiness(plan(), setOf("a", "b"), setOf("a"), mapOf(
            PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isPacked = true),
            PlannerGearPreparationKey("p", "b") to PlannerGearPreparationState(isPacked = true)
        ))
        assertEquals(1, result.packedGear)
        assertEquals(setOf("b"), result.missingGearIds)
        assertEquals(50, result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun blankGearReferenceIsMissingEvenWhenCallerProvidesMatchingInventoryId() {
        val result = assessPlannerReadiness(plan(), setOf(" ", "valid"), setOf(" ", "valid"), mapOf(
            PlannerGearPreparationKey("p", " ") to PlannerGearPreparationState(isPacked = true),
            PlannerGearPreparationKey("p", "valid") to PlannerGearPreparationState(isPacked = true)
        ))
        assertEquals(setOf(" "), result.missingGearIds)
        assertEquals(1, result.packedGear)
        assertEquals(50, result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun unresolvedKitsCannotAppearComplete() {
        val result = assessPlannerReadiness(
            plan().copy(gearKitIds = listOf("missing")),
            emptyList(),
            emptyList(),
            emptyMap(),
        )
        assertEquals(1, result.unresolvedKitCount)
        assertNull(result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun identicalDuplicateKitsStayUnresolvedInSelectionAndReadiness() {
        val kit = GearKit("day", "День", listOf("a"), false)
        val twins = plan().copy(gearKitIds = listOf("day"))
        val refs = resolvePlannerGearReferences(twins, listOf(kit, kit), listOf("a"))
        assertEquals(setOf("day"), refs.unresolvedKitIds)
        assertTrue(refs.expectedIds.isEmpty())
        val packing = plannerTripGearSelection(twins, listOf(kit, kit), emptyMap())
        assertEquals(setOf("day"), packing.unresolvedKitIds)
        assertTrue(packing.itemIds.isEmpty())
        val result = assessPlannerReadiness(twins, listOf(kit, kit), emptyList(), emptyMap())
        assertEquals(1, result.unresolvedKitCount)
        assertNull(result.percent)
    }

    @Test
    fun selectedGearIsDeduplicatedAndOtherPlansAreIgnored() {
        val result = assessPlannerReadiness(plan(listOf(
            PlannerChecklistEntry(title = "Аптечка", kind = PlannerChecklistKind.REQUIRED_ITEM, isCompleted = true)
        )), setOf("a"), setOf("a", "b"), mapOf(
            PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isPacked = true, isSelected = true),
            PlannerGearPreparationKey("other", "b") to PlannerGearPreparationState(isSelected = true)
        ))
        assertEquals(1, result.totalGear)
        assertEquals(100, result.percent)
        assertTrue(result.isPreparationComplete)
    }

    private fun item(id: String, quantity: Int = 1) = GearItem(
        id = id, name = "Synthetic", category = GearCategory.OTHER, direction = GearDirection.UNIVERSAL,
        photoFileName = null, brand = null, model = null, purchasedAt = null,
        condition = GearCondition.entries.first(), cost = null, quantity = quantity,
        description = "", notes = "", createdAt = 1L, updatedAt = 1L,
    )

    @Test
    fun inventoryIsScannedLinearlyRegardlessOfCatalogSize() {
        val counts = listOf(128, 1024).map { size ->
            val rows = List(size) { item("item-$it") }
            var reads = 0
            val instrumented = object : AbstractList<GearItem>() {
                override val size: Int get() = rows.size
                override fun get(index: Int): GearItem {
                    reads++
                    return rows[index]
                }
            }
            val result = assessPlannerReadiness(
                plan().copy(gearKitIds = listOf("kit")),
                listOf(GearKit("kit", "Kit", listOf("item-1", "item-${size - 1}"), false)),
                instrumented,
                mapOf(PlannerGearPreparationKey("p", "item-1") to PlannerGearPreparationState(isPacked = true)),
            )
            assertEquals(2, result.totalGear)
            assertEquals(1, result.packedGear)
            assertEquals(50, result.percent)
            assertTrue(result.missingGearIds.isEmpty())
            size to reads
        }
        println("Planner inventory reads: $counts")
        assertTrue("Inventory exceeded a fixed number of passes: $counts", counts.all { (size, reads) -> reads <= size * 3 })
    }

    @Test
    fun stockedInventoryRefusesEveryDuplicateAndPreservesMissingReferenceOrder() {
        val requested = listOf("missing", "dup", "stocked", "empty", " ", "identical")
        val duplicate = item("identical")
        val rows = listOf(item("dup", 0), item("dup"), item("stocked"), item("empty", 0), item(" "), duplicate, duplicate)
        val states = requested.associate { PlannerGearPreparationKey("p", it) to PlannerGearPreparationState(isPacked = true) }
        for (order in listOf(rows, rows.reversed())) {
            val result = assessPlannerReadiness(
                plan().copy(gearKitIds = listOf("kit")),
                listOf(GearKit("kit", "Kit", requested, false)),
                order,
                states,
            )
            assertEquals(listOf("missing", "dup", "empty", " ", "identical"), result.missingGearIds.toList())
            assertEquals(6, result.totalGear)
            assertEquals(1, result.packedGear)
            assertFalse(result.isPreparationComplete)
        }
    }
}
