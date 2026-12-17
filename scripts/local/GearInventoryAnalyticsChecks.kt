package ru.dikora.app.data.gear

import java.time.LocalDate
import kotlin.random.Random

private fun item(id: String, condition: GearCondition, quantity: Int, date: LocalDate? = null) =
    GearItem(id, "Снаряжение $id", GearCategory.OTHER, GearDirection.UNIVERSAL,
        null, null, null, null, condition, null, quantity, "", "", 1L, 1L,
        GearCare(expiresOn = date))

private fun reference(kit: GearKit, inventory: Map<String, GearItem>, date: LocalDate?): GearKitHealth {
    val positions = kit.itemIds.toSet()
    return GearKitHealth(kit.id, positions.size,
        positions.filterNot { inventory.containsKey(it) }.toSet(),
        positions.filter { inventory[it]?.condition == GearCondition.REPAIR }.toSet(),
        positions.filter { inventory[it]?.condition == GearCondition.WORN }.toSet(),
        positions.filter { inventory[it]?.quantity == 0 }.toSet(),
        if (date == null) emptySet() else positions.filter { id ->
            val care = inventory[id]?.care
            listOfNotNull(care?.expiresOn, care?.serviceOn).any { it <= date }
        }.toSet())
}

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    fun kit(id: String, refs: List<String>) = GearKit(id, id, refs, false)
    val today = LocalDate.of(2026, 12, 18)
    test("stock condition and maintenance checks can overlap without changing order") {
        val rows = listOf(item("a", GearCondition.WORN, 0, today),
            item("b", GearCondition.REPAIR, 1, today.plusDays(1)),
            item("c", GearCondition.REPAIR, 0).let { it.copy(care = it.care.copy(serviceOn = today.minusDays(1))) })
        val byId = rows.associateBy { it.id }
        val packing = kit("known", listOf("c", "missing", "a", "c", "b", ""))
        val actual = classifyGearKitHealth(packing, byId, today)
        check(actual == reference(packing, byId, today))
        check(actual.dateReviewItemIds.toList() == listOf("c", "a") &&
            actual.repairItemIds.toList() == listOf("c", "b") &&
            actual.outOfStockItemIds.toList() == listOf("c", "a"))
        check(classifyGearKitHealth(packing, byId, null).dateReviewItemIds.isEmpty())
    }
    test("analyzer omits conflicting records and preserves identical duplicates") {
        val a = item("same", GearCondition.GOOD, 1)
        val conflict = item("conflict", GearCondition.REPAIR, 2)
        val kit = kit("ok", listOf("same", "conflict", "negative", "missing", "same"))
        val badKit = kit("duplicate", listOf("same"))
        val snapshot = GearSnapshot(listOf(a, a.copy(), conflict, conflict.copy(quantity = 1),
            item("negative", GearCondition.GOOD, -1), item("", GearCondition.GOOD, 2)),
            listOf(kit, kit.copy(), badKit, badKit.copy(itemIds = emptyList())))
        val actual = analyzeGearInventory(snapshot, today)
        check(actual.distinctItems == 1 && actual.excludedItemIds == setOf("conflict", "negative", "") &&
            actual.excludedKitIds == setOf("duplicate") && actual.kits == listOf(reference(kit, mapOf("same" to a), today)))
    }
    test("fixed-seed variants agree with independent classification oracle") {
        val rng = Random(54114)
        val conditions = GearCondition.entries
        repeat(300) {
            val rows = (0 until 50).map { i ->
                item("$i", conditions.random(rng), rng.nextInt(0, 5), today.plusDays(rng.nextLong(-2, 3)))
            }.associateBy { it.id }
            val stored = kit("sample", List(rng.nextInt(0, 120)) { "${rng.nextInt(0, 80)}" })
            val scope = if (rng.nextBoolean()) today else null
            check(classifyGearKitHealth(stored, rows, scope) == reference(stored, rows, scope))
        }
    }
    test("inventory classification uses one lookup per distinct reference") {
        val inventory = (0 until 10_000).associate { n -> "$n" to item("$n", GearCondition.GOOD, 1, today) }
        val ids = (9_500 until 10_500).map(Int::toString)
        val packing = kit("large", ids + ids.take(50))
        var lookups = 0
        val counted = object : Map<String, GearItem> by inventory {
            override fun get(key: String): GearItem? { lookups++; return inventory[key] }
        }
        check(classifyGearKitHealth(packing, counted, today) == reference(packing, inventory, today))
        println("GEAR_CLASSIFIER inventory=${inventory.size} distinct_refs=${ids.size} map_gets=$lookups")
        check(lookups == ids.size) { "each kit position must read the inventory once" }
    }
    println("Gear inventory analytics: $count scenarios passed")
}
