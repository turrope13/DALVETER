package ru.dikora.app.data.gear

fun main() {
    fun test(name: String, run: () -> Unit) { run(); println("PASS $name") }
    fun item(id: String, quantity: Int = 3, grams: Long? = 100L) =
        GearItem(id, "Одинаковое название", GearCategory.OTHER, GearDirection.UNIVERSAL,
            null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1, 1, GearCare(grams))
    fun estimate(ids: List<String>, inventory: List<GearItem>, quantities: Map<String, Int> = emptyMap()) =
        checkNotNull(estimateGearPack(GearKit("kit", "Комплект", ids, false), inventory,
            quantities.mapValues { (id, quantity) -> GearPackInput(quantity, inventory.firstOrNull { it.id == id }?.care?.unitGrams) }))
    test("duplicate references and independent identical labels") {
        val a = "abcdefgh-1"
        val b = "abcdefgh-2"
        val inventory = listOf(item(a), item(b))
        val e = estimate(listOf(a,a,b), inventory, mapOf(a to 3, b to 2))
        val p = checkNotNull(reviewGearPackingProgress(e, mapOf(a to "2", b to "1")))
        check(p.packedUnits == 3L && p.remainingUnits == 2L && p.remainingById == mapOf(a to 1,b to 1))
        check(p.knownPackedGrams == 300L && !p.allPacked)
        check(packingPositionNumbers(listOf(a,a,b)) == mapOf(a to 1,b to 2))
    }
    test("conflicting and missing inventory cannot confirm positive counts") {
        val e = estimate(listOf("a","missing"), listOf(item("a"),item("a",2)))
        val p = checkNotNull(reviewGearPackingProgress(e, mapOf("a" to "1","missing" to "1")))
        check(p.invalidIds == setOf("a","missing") && p.packedUnits == 0L && !p.allPacked)
        check(reviewGearPackingProgress(e, mapOf("foreign" to "1")) == null)
    }
    test("invalid edits are excluded and can recover without inventory mutation") {
        val inventory = listOf(item("a",3))
        val e = estimate(listOf("a"),inventory,mapOf("a" to 3))
        check(reviewGearPackingProgress(e,mapOf("a" to "3"))?.allPacked == true)
        val reduced = estimate(listOf("a"),inventory,mapOf("a" to 2))
        check(reviewGearPackingProgress(reduced,mapOf("a" to "3"))?.invalidIds == setOf("a"))
        check(reviewGearPackingProgress(reduced,mapOf("a" to "2"))?.allPacked == true)
        val lowStock = estimate(listOf("a"),listOf(item("a",1)),mapOf("a" to 2))
        check(reviewGearPackingProgress(lowStock,mapOf("a" to "2"))?.packedUnits == 0L)
        check(reviewGearPackingProgress(e,mapOf("a" to "1.5"))?.invalidIds == setOf("a"))
        check(reviewGearPackingProgress(e,emptyMap())?.packedUnits == 0L && inventory.single().quantity == 3)
    }
    test("zero quantity stock and known zero mass") {
        val e = estimate(listOf("zero","stock","mass"),listOf(item("zero",0),item("stock",0),item("mass",1,0)),
            mapOf("zero" to 0,"stock" to 1,"mass" to 1))
        val p = checkNotNull(reviewGearPackingProgress(e,mapOf("stock" to "1","mass" to "1")))
        check(p.invalidIds == setOf("stock") && p.knownPackedGrams == 0L && !p.allPacked)
        check(reviewGearPackingProgress(estimate(listOf("zero"),listOf(item("zero",0)),mapOf("zero" to 0)),emptyMap())?.allPacked == false)
    }
    test("unknown packed mass and unresolved kit remain distinct") {
        val e = estimate(listOf("a"),listOf(item("a",1,null)))
        val p = checkNotNull(reviewGearPackingProgress(e,mapOf("a" to "1")))
        check(p.allPacked && p.completePackedGrams == null)
        check(reviewGearPackingProgress(e,mapOf("a" to "1"),1)?.allPacked == false)
    }
    test("maximum supported quantity and unit weight") {
        val e = estimate(listOf("a"),listOf(item("a",100000,100000000)),mapOf("a" to 100000))
        val p = checkNotNull(reviewGearPackingProgress(e,mapOf("a" to "100000")))
        check(p.allPacked && p.completePackedGrams == 10000000000000L)
    }
}
