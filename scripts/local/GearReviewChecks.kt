import ru.dikora.app.data.gear.*
import java.math.BigDecimal
private fun item(id: String, cost: Double? = 10.0, quantity: Int = 1, condition: GearCondition = GearCondition.GOOD) = GearItem(id, "Предмет $id", GearCategory.OTHER, GearDirection.UNIVERSAL, null, null, null, null, condition, cost, quantity, "", "", 1, 1)
private fun kit(id: String, vararg refs: String) = GearKit(id, id, refs.toList(), false)
private var count = 0
private fun scenario(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
private fun bd(s: String) = BigDecimal(s)
fun main() {
    scenario("empty inventory") { val r = summarizeGearValues(emptyList()); check(r.positions == 0 && r.units == 0L && r.knownCost.compareTo(bd("0")) == 0 && r.completeCost != null) }
    scenario("decimal addition") { check(summarizeGearValues(listOf(item("a", .1), item("b", .2))).knownCost.compareTo(bd("0.3")) == 0) }
    scenario("record cost not multiplied") { val r = summarizeGearValues(listOf(item("a", 12.5, 3))); check(r.units == 3L && r.completeCost!!.compareTo(bd("12.5")) == 0) }
    scenario("unknown price not zero") { val r = summarizeGearValues(listOf(item("a", null), item("b", 5.0))); check(r.unknownCostIds == setOf("a") && r.completeCost == null && r.knownCost.compareTo(bd("5")) == 0) }
    scenario("explicit zero cost known") { check(summarizeGearValues(listOf(item("a", 0.0))).completeCost != null) }
    scenario("invalid cost rejected") { val r = summarizeGearValues(listOf(item("a", Double.NaN), item("b", -1.0), item("c", Double.POSITIVE_INFINITY))); check(r.unknownCostIds.size == 3 && r.completeCost == null) }
    scenario("conflicting inventory rows excluded") { val r = summarizeGearValues(listOf(item("a", 1.0), item("a", 2.0))); check(r.excludedIds == setOf("a") && r.positions == 0 && r.completeCost == null) }
    scenario("identical duplicates counted once") { val a = item("a"); check(summarizeGearValues(listOf(a,a)).positions == 1) }
    scenario("invalid ids and quantities") { val r = summarizeGearValues(listOf(item("", 1.0), item("b", 1.0, -1))); check(r.excludedIds == setOf("", "b")) }
    scenario("large values finite sum") { check(summarizeGearValues(listOf(item("a", Double.MAX_VALUE), item("b", Double.MAX_VALUE))).knownCost > BigDecimal.valueOf(Double.MAX_VALUE)) }
    scenario("shared and unique references") { val r = compareGearKits(kit("l","a","b","b"), kit("r","b","c"), listOf(item("a"), item("b"), item("c"))); check(r.sharedIds == setOf("b") && r.leftOnlyIds == setOf("a") && r.rightOnlyIds == setOf("c")) }
    scenario("missing record and incomplete cost") { val r = compareGearKits(kit("l","a","missing"), kit("r","a"), listOf(item("a"))); check(r.left.unresolvedIds == setOf("missing") && r.left.values.completeCost == null && r.right.values.completeCost != null) }
    scenario("conflicting item unresolved") { val r = compareGearKits(kit("l","a"), kit("r"), listOf(item("a",1.0),item("a",2.0))); check(r.left.unresolvedIds == setOf("a")) }
    scenario("condition and stock issues") { val r = compareGearKits(kit("l","a","b","c"),kit("r"),listOf(item("a",condition=GearCondition.REPAIR),item("b",condition=GearCondition.WORN),item("c",quantity=0))); check(r.left.repairIds==setOf("a") && r.left.wornIds==setOf("b") && r.left.outOfStockIds==setOf("c")) }
    scenario("empty kits") { val r=compareGearKits(kit("l"),kit("r"),emptyList()); check(r.sharedIds.isEmpty() && r.left.values.positions==0) }
    scenario("unrelated inventory excluded") { val r=compareGearKits(kit("l","a"),kit("r"),listOf(item("a"),item("b",1000.0))); check(r.left.values.knownCost.compareTo(bd("10"))==0) }
    scenario("packing exact shortage rows") { val e=estimateGearPack(kit("k","a","b"),listOf(item("a",quantity=1),item("b",quantity=2)),mapOf("a" to GearPackInput(3,10),"b" to GearPackInput(1,10)))!!; val r=reviewPackingDetails(e); check(r.shortages.map{it.id}==listOf("a") && r.shortages.single().shortage==2) }
    scenario("unknown stock distinct from shortage") { val e=estimateGearPack(kit("k","a"),emptyList(),emptyMap())!!; val r=reviewPackingDetails(e); check(r.unknownStock.map{it.id}==listOf("a") && r.shortages.isEmpty()) }
    scenario("zero requested not flagged") { val e=estimateGearPack(kit("k","a"),emptyList(),mapOf("a" to GearPackInput(0,null)))!!; val r=reviewPackingDetails(e); check(r.unknownStock.isEmpty() && r.unknownWeight.isEmpty()) }
    scenario("unknown weight and condition independent") { val e=estimateGearPack(kit("k","a","b"),listOf(item("a",condition=GearCondition.REPAIR),item("b",condition=GearCondition.WORN)),emptyMap())!!; val r=reviewPackingDetails(e); check(r.unknownWeight.size==2 && r.conditionIssues.size==2) }
    scenario("large kit preserves order and membership") {
        val ids=(0 until 10000).map { "i$it" }
        val e=estimateGearPack(GearKit("large","Large",ids+ids.take(100),false),ids.map { item(it) },ids.associateWith { GearPackInput(1,1L) })!!
        check(e.lines.map { it.id }==ids && e.completeGrams==10000L && e.units==10000L)
    }
    scenario("large kit rejects unknown input") {
        val ids=(0 until 10000).map { "i$it" }
        check(estimateGearPack(GearKit("large","Large",ids,false),emptyList(),mapOf("absent" to GearPackInput(1,1L)))==null)
    }
    println("DALVETER gear review: $count scenarios passed")
}
