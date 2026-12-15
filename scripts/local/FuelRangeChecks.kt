import ru.dikora.app.data.core.*
import java.math.BigDecimal
import kotlin.random.Random
fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    fun estimate(stock: String, rate: String, reserve: Int) = estimateFieldFuelRange(stock.toBigDecimal(), rate.toBigDecimal(), reserve)
    test("50 liters at 10 l/100km with 25 percent reserve") { check(estimate("50", "10", 25) == FieldFuelRange("500.00".toBigDecimal(), "400.00".toBigDecimal())) }
    test("zero stock") { check(estimate("0", "10", 20) == FieldFuelRange("0.00".toBigDecimal(), "0.00".toBigDecimal())) }
    test("no reserve equals total range") { val r = estimate("11", "3", 0)!!; check(r.withReserveKm == r.withoutReserveKm && r.withReserveKm == "366.66".toBigDecimal()) }
    test("100 percent reserve") { check(estimate("10", "10", 100)!!.withReserveKm == "50.00".toBigDecimal()) }
    test("fractional fuel rounded down") { check(estimate("0.000001", "1000", 100)!!.withReserveKm == "0.00".toBigDecimal()) }
    test("negative fuel rejected") { check(estimate("-1", "10", 20) == null) }
    test("fuel maximum") { check(estimate("10000", "0.01", 0)!!.withReserveKm == "100000000.00".toBigDecimal()); check(estimate("10000.000001", "1", 0) == null) }
    test("consumption bounds") { for (rate in listOf("-1", "0", "0.009999", "1000.000001")) check(estimate("1",rate,20)==null); check(estimate("1","1000",20)!=null) }
    test("reserve bounds") { check(estimate("1","1",-1)==null && estimate("1","1",101)==null) }
    test("excess precision rejected") { check(estimate("1.0000001","1",0)==null && estimate("1","1.0000001",0)==null && estimate("1E+1","1",0)==null) }
    test("5000 deterministic conservative estimates") {
        val random = Random(43)
        repeat(5000) {
            val stock = BigDecimal.valueOf(random.nextLong(0,10000000001L), 6)
            val rate = BigDecimal.valueOf(random.nextLong(10000L,1000000001L), 6)
            val reserve = random.nextInt(0,101)
            val r = estimateFieldFuelRange(stock,rate,reserve)!!
            check(r.withReserveKm >= BigDecimal.ZERO && r.withReserveKm <= r.withoutReserveKm)
            val cost = r.withReserveKm.multiply(rate).multiply(BigDecimal.valueOf(100L+reserve))
            val budget = stock.multiply(BigDecimal("10000"))
            check(cost <= budget)
            check(r.withReserveKm.add(BigDecimal("0.01")).multiply(rate).multiply(BigDecimal.valueOf(100L+reserve)) > budget)
        }
    }
    println("FUEL_RANGE_PASS=$count; GENERATED_CASES=5000")
}
