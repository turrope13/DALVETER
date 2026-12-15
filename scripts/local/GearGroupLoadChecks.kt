import ru.dikora.app.data.gear.*
import java.math.BigInteger
import kotlin.random.Random

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    fun load(known: Long, complete: Long? = known, n: Int = 3, limit: Long? = 10_000) =
        checkNotNull(estimateGearGroupLoad(known, complete, n, limit))
    test("equal split") { check(load(24_000).let { it.completeAverageGramsRoundedUp == 8000L && it.remainingGrams == 6000L }) }
    test("round up fractional gram") { check(load(10).knownAverageGramsRoundedUp == 4L) }
    test("zero load and zero limit") { check(load(0, limit = 0).status == GearGroupLimitStatus.TOTAL_WITHIN_LIMIT) }
    test("exact group capacity") { check(load(30_000).let { it.remainingGrams == 0L && it.status == GearGroupLimitStatus.TOTAL_WITHIN_LIMIT }) }
    test("known overload") { check(load(31_000).let { it.knownExcessGrams == 1000L && it.status == GearGroupLimitStatus.EXCEEDED }) }
    test("partial overload remains visible") { check(load(31_000, null).let { it.knownExcessGrams == 1000L && it.remainingGrams == null && it.status == GearGroupLimitStatus.EXCEEDED }) }
    test("partial within capacity stays unknown") { check(load(1000, null).let { it.status == GearGroupLimitStatus.UNKNOWN && it.completeAverageGramsRoundedUp == null && it.remainingGrams == null }) }
    test("no chosen capacity") { check(load(1000, limit = null).let { it.status == GearGroupLimitStatus.NOT_SET && it.capacityGrams == null && it.knownExcessGrams == null }) }
    test("invalid participant count") { check(listOf(0, -1, 1001, Int.MAX_VALUE).all { estimateGearGroupLoad(1,1,it,1) == null }) }
    test("invalid mass and limit") { check(estimateGearGroupLoad(-1,null,1,null)==null); check(estimateGearGroupLoad(1,2,1,null)==null); check(estimateGearGroupLoad(1,1,1,-1)==null); check(estimateGearGroupLoad(1,1,1,100_000_001)==null) }
    test("maximum capacity") { check(load(100_000_000_000L,n=1000,limit=100_000_000).capacityGrams == 100_000_000_000L) }
    test("Long maximum rounding") { check(load(Long.MAX_VALUE,n=1).knownAverageGramsRoundedUp == Long.MAX_VALUE); check(load(Long.MAX_VALUE,n=2).knownAverageGramsRoundedUp == Long.MAX_VALUE/2+1) }
    test("unsigned input boundaries") { check(parseGearUnsignedInput("100000000",9,100_000_000)==100_000_000L); check(parseGearUnsignedInput("0",9,100_000_000)==0L); check(parseGearUnsignedInput("1000000000",9,100_000_000)==null) }
    test("reject ambiguous and oversized input") { for (raw in listOf("", " ", " 1", "+1", "-1", "1e2", "1.0", "١", "9".repeat(100_000))) check(parseGearUnsignedInput(raw,9,100_000_000)==null) }
    test("overflow input and caller limits") { check(parseGearUnsignedInput("9223372036854775808",19,Long.MAX_VALUE)==null); check(parseGearUnsignedInput("100001",6,100_000)==null); check(parseGearUnsignedInput("1000",4,1000)==1000L); check(parseGearUnsignedInput("1",0,10)==null) }
    test("5000 randomized cases against BigInteger") {
        val random=Random(45)
        repeat(5000) {
            val mass=random.nextLong(0,Long.MAX_VALUE); val people=random.nextInt(1,1001); val cap=random.nextLong(0,100_000_001)
            val complete=random.nextBoolean(); val actual=load(mass, mass.takeIf { complete },people,cap)
            val divisor=BigInteger.valueOf(people.toLong()); val expected=BigInteger.valueOf(mass).add(divisor).subtract(BigInteger.ONE).divide(divisor).longValueExact()
            check(actual.knownAverageGramsRoundedUp==expected)
            val capacity=cap*people; check(actual.capacityGrams==capacity)
            check(actual.status==when { mass>capacity -> GearGroupLimitStatus.EXCEEDED; !complete -> GearGroupLimitStatus.UNKNOWN; else -> GearGroupLimitStatus.TOTAL_WITHIN_LIMIT })
            check(actual.knownExcessGrams==(mass-capacity).coerceAtLeast(0L))
            check(actual.remainingGrams==(capacity-mass).coerceAtLeast(0L).takeIf { complete })
        }
    }
    println("GEAR_GROUP_PASS=$count; GENERATED_CASES=5000")
}
