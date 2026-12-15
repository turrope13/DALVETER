import java.math.BigDecimal
import java.math.BigInteger
import kotlin.random.Random
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceCoordinateFormatter
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.map.*
import ru.dikora.app.data.core.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.safety.*

private val counts = linkedMapOf<String, IntArray>()
private fun test(group: String, label: String, verify: () -> Boolean) {
    val count = counts.getOrPut(group) { intArrayOf(0, 0) }
    count[0]++
    val result = runCatching(verify)
    if (result.getOrDefault(false)) count[1]++
    else if (count[0] <= 60) println("FAIL $group $label " + (result.exceptionOrNull()?.javaClass?.simpleName ?: "mismatch"))
}
fun main() {
    val compass = listOf("С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ")
    for (i in 0..7) {
        val boundary = 22.5 + 45 * i
        test("map", "below-$i") { OfflineGeodesy.cardinalDirection(Math.nextDown(boundary)) == compass[i] }
        test("map", "exact-$i") { OfflineGeodesy.cardinalDirection(boundary) == compass[(i+1)%8] }
        test("map", "above-$i") { OfflineGeodesy.cardinalDirection(Math.nextUp(boundary)) == compass[(i+1)%8] }
    }
    for (v in listOf(-1.0, 360.000001, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY))
        test("map", "invalid") { OfflineGeodesy.cardinalDirection(v) == null }
    test("map", "0 and 360") { OfflineGeodesy.cardinalDirection(0.0) == "С" && OfflineGeodesy.cardinalDirection(360.0) == "С" }
    val rng=Random(41872)
    repeat(3000) {
        val d=rng.nextDouble(0.0,360.0)
        val expected=compass[(0..7).firstOrNull { d < 22.5+45*it } ?: 0]
        test("map", "generated") { OfflineGeodesy.cardinalDirection(d)==expected }
    }

    for (s in listOf("1000000000","1000000000.0","1000000000,00"," 1000000000 "))
        test("field", "maximum") { parseFieldMoneyKopecks(s)==100_000_000_000L }
    for (s in listOf("1000000000.01","1000000001","9999999999","-1","1e3","1.234","0000000000"," ".repeat(65)))
        test("field", "reject") { parseFieldMoneyKopecks(s)==null }
    test("field","ordinary") { parseFieldMoneyKopecks("999999999,99")==99_999_999_999L && parseFieldMoneyKopecks("0")==0L }
    test("field","limit accepted by budget") { estimateFieldBudget(100_000_000_000L,listOf(100_000_000_000L,0,0,0,0))?.remainingKopecks==0L }

    for (scale in listOf(-65,65,-1000,1000,Int.MIN_VALUE))
        test("planner","reject scale $scale") { compareExpeditionStock(BigDecimal(BigInteger.ONE,scale),BigDecimal("1.0000"))==null }
    for (scale in listOf(-64,-8,0,2,4,64)) {
        val target=BigDecimal(BigInteger.valueOf(5),scale)
        val available=BigDecimal("1.0000")
        val difference=available.subtract(target)
        test("planner","valid scale $scale") {
            val balance=compareExpeditionStock(target,available)
            balance!=null && balance.deficit.compareTo(difference.negate().max(BigDecimal.ZERO))==0 &&
                balance.surplus.compareTo(difference.max(BigDecimal.ZERO))==0
        }
    }
    test("planner","estimate compatible") {
        val t=estimateExpeditionResources(1440,2,BigDecimal("1.5"),null,null,10)?.waterLiters
        compareExpeditionStock(t,BigDecimal("2"))?.deficit?.compareTo(BigDecimal("1.30"))==0
    }

    for (d in listOf(1L,60_000L,60_001L,Long.MAX_VALUE/2,Long.MAX_VALUE)) {
        for (n in listOf(Long.MIN_VALUE,Long.MIN_VALUE+1,-1L,0L,1L,d-1,d,Long.MAX_VALUE)) {
            val plan=SafetyPlan(title="test",type=SafetyTripType.HIKE,returnAt=d)
            val delta=BigInteger.valueOf(d).subtract(BigInteger.valueOf(n)).max(BigInteger.ZERO)
            val expect=delta.add(BigInteger.valueOf(59999L)).divide(BigInteger.valueOf(60000L)).longValueExact()
            test("safety","extreme $d/$n") { safetyRemainingMinutes(plan,n)==expect }
        }
    }
    repeat(5000) {
        val d=rng.nextLong(1L,Long.MAX_VALUE)
        val n=rng.nextLong()
        val expect=BigInteger.valueOf(d).subtract(BigInteger.valueOf(n)).max(BigInteger.ZERO).add(BigInteger.valueOf(59999L)).divide(BigInteger.valueOf(60000L)).longValueExact()
        test("safety","generated") { safetyRemainingMinutes(SafetyPlan(title="test",type=SafetyTripType.HIKE,returnAt=d),n)==expect }
    }
    test("safety","inactive") { safetyRemainingMinutes(SafetyPlan(title="test",type=SafetyTripType.HIKE,returnAt=123L,status=SafetyPlanStatus.RETURNED),0)==null }
    test("safety","missing") { safetyRemainingMinutes(SafetyPlan(title="test",type=SafetyTripType.HIKE),0)==null }

    for (invalid in listOf(Double.NaN,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY)) {
        for (p in listOf(SketchPoint(invalid,1.0),SketchPoint(1.0,invalid))) {
            test("routes","reject nonfinite point") {
                val result=RouteSketch(mapOf("a" to p,"b" to SketchPoint(2.0,3.0)),listOf("a" to "b")).fit(100.0,80.0,5.0)
                result.points.isEmpty() && result.lines.isEmpty()
            }
        }
    }
    test("routes","valid layout") {
        val result=RouteSketch(mapOf("a" to SketchPoint(1.0,1.0),"b" to SketchPoint(3.0,3.0)),listOf("a" to "b")).fit(100.0,80.0,5.0)
        result.points.size==2 && result.lines.size==1 && result.points.values.all { it.x in 0.0..100.0 && it.y in 0.0..80.0 }
    }
    test("routes","invalid width") { RouteSketch(mapOf("a" to SketchPoint(1.0,1.0)),emptyList()).fit(Double.NaN,80.0,0.0).points.isEmpty() }

    val sentinel="SYNTHETIC_ONLY_SUFFIX"
    for (param in listOf("token","access_token","api_key","signature","code","password")) {
        val value="https://example.invalid/?"+param+"=[скрыто]"+sentinel+"&page=2"
        test("privacy_search","masked prefix $param") {
            val redacted=redactSensitiveText(value)
            sentinel !in redacted && "page=2" in redacted && redactSensitiveText(redacted)==redacted
        }
    }
    test("privacy_search","ordinary URL") { redactSensitiveText("https://example.invalid/?page=2")=="https://example.invalid/?page=2" }
    for (format in CoordinateDisplayFormat.values()) {
        val coord=PlaceCoordinateFormatter.format(55.75,37.62,format)
        test("privacy_search","prior coordinate fix $format") { "[координаты скрыты]" in redactSensitiveText(coord) }
    }
    for ((group,c) in counts) println("RESULT\t$group\t"+c[1]+"\t"+c[0])
}
