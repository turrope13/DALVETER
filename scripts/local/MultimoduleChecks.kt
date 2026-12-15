import ru.dikora.app.data.core.*
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.weather.*
import dalveter.ai.engine.*
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.CancellationException

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    val huge = " ".repeat(100_000)
    test("field decimal rejects oversized input") { check(parseFieldDecimal(huge + "1") == null) }
    test("field money rejects oversized input") { check(parseFieldMoneyKopecks(huge + "1") == null) }
    test("field decimal boundary") { check(parseFieldDecimal(" ".repeat(63) + "1") == BigDecimal.ONE); check(parseFieldDecimal(" ".repeat(64) + "1") == null) }
    test("field money boundary") { check(parseFieldMoneyKopecks(" ".repeat(63) + "1") == 100L); check(parseFieldMoneyKopecks(" ".repeat(64) + "1") == null) }
    test("field Russian decimal and money") { check(parseFieldDecimal("1,25") == BigDecimal("1.25")); check(parseFieldMoneyKopecks("123,45") == 12345L) }
    test("field valid extreme amounts") { check(parseFieldMoneyKopecks("999999999,99") == 99999999999L); check(parseFieldDecimal("99999999.999999") == BigDecimal("99999999.999999")) }
    test("field rejects nondecimal forms") { for (s in listOf("1e3", "-1", "+1", "1.2.3", "NaN", "")) { check(parseFieldDecimal(s) == null); check(parseFieldMoneyKopecks(s) == null) } }
    test("fuel reserve before rounding") { val f = estimateFieldFuel(BigDecimal("125"), BigDecimal("8"), 20)!!; check(f.requiredLiters == BigDecimal("10.00") && f.withReserveLiters == BigDecimal("12.00")) }
    test("return budget rejects overflow") { check(compareFieldReturnBudget(FieldTravelEstimate(1, Long.MAX_VALUE), 1, 1) == null) }
    test("gear rejects oversized mass") { check(parseGearCare(huge + "1", "", "") == null) }
    test("gear rejects oversized optional dates") { check(parseGearCare("", huge, "") == null); check(parseGearCare("", "", huge) == null) }
    test("gear boundary and clear") { check(parseGearCare(" ".repeat(63) + "1", "", "") == GearCare(1)); check(parseGearCare(" ".repeat(64) + "1", "", "") == null); check(parseGearCare("", " ", "") == GearCare()) }
    test("gear leap date and zero weight") { check(parseGearCare("0", "2028-02-29", "") == GearCare(0, LocalDate.parse("2028-02-29"))); check(parseGearCare("0", "2027-02-29", "") == null) }
    test("gear invalid weights") { check(parseGearCare("100000001", "", "") == null); check(parseGearCare("-1", "", "") == null) }
    val plan = SafetyPlan(id="a", title="Test", type=SafetyTripType.HIKE, returnAt=3_600_000L)
    test("warning before window") { check(safetyReminderTimes(plan, 1_000_000L) == SafetyReminderTimes(1_800_000L, 3_600_000L)) }
    test("warning at window opening") { check(safetyReminderTimes(plan, 1_800_000L) == SafetyReminderTimes(1_801_000L, 3_600_000L)) }
    test("warning inside window") { check(safetyReminderTimes(plan, 2_500_000L) == SafetyReminderTimes(2_501_000L, 3_600_000L)) }
    test("warning just before due") { check(safetyReminderTimes(plan, 3_598_999L) == SafetyReminderTimes(3_599_999L, 3_600_000L)) }
    test("no warning when due within delay") { check(safetyReminderTimes(plan, 3_599_000L) == SafetyReminderTimes(null, 3_600_000L)); check(safetyReminderTimes(plan, 3_599_999L) == SafetyReminderTimes(null, 3_600_999L)) }
    test("overdue schedules only due notice") { check(safetyReminderTimes(plan, 3_600_000L) == SafetyReminderTimes(null, 3_601_000L)); check(safetyReminderTimes(plan, 4_000_000L) == SafetyReminderTimes(null, 4_001_000L)) }
    test("invalid plans do not schedule") { for (p in listOf(plan.copy(id=" "), plan.copy(returnAt=null), plan.copy(returnAt=0), plan.copy(status=SafetyPlanStatus.RETURNED), plan.copy(status=SafetyPlanStatus.CANCELLED))) check(safetyReminderTimes(p, 1) == null) }
    test("invalid clock and overflow") { for (n in listOf(0L, -1L, Long.MAX_VALUE, Long.MAX_VALUE-999L)) check(safetyReminderTimes(plan,n)==null); check(safetyReminderTimes(plan,Long.MAX_VALUE-1000)==SafetyReminderTimes(null,Long.MAX_VALUE)) }
    test("alarm decisions still enforce deadline and identity") { check(safetyAlarmDecision(plan,3_600_000L,true,2_000_000L)==SafetyAlarmDecision.DELIVER); check(safetyAlarmDecision(plan,3_599_999L,false,4_000_000L)==SafetyAlarmDecision.IGNORE); check(safetyAlarmDecision(plan,3_600_000L,true,4_000_000L)==SafetyAlarmDecision.IGNORE) }
    test("generated warning targets respect actual window") {
        for (now in 1L..4_000_000L step 1379) {
            val t = safetyReminderTimes(plan, now)!!
            check(t.dueAt >= now + 1000 && t.dueAt >= plan.returnAt!!)
            t.warningAt?.let { check(it >= now + 1000 && it < plan.returnAt!!); check(safetyAlarmDecision(plan,plan.returnAt!!,true,it)==SafetyAlarmDecision.DELIVER) }
        }
    }
    test("AI cancellation propagated and consent consumed") { var calls=0; val g=ReadGate(ReadAdapter { calls++; throw CancellationException("cancel") }); val a=g.approve(ReadAction.ReviewRoute,true)!!; check(runCatching { g.execute(a) }.exceptionOrNull() is CancellationException); check(g.execute(a)==null && calls==1) }
    test("AI ordinary errors hidden and consent consumed") { var calls=0; val g=ReadGate(ReadAdapter { calls++; error("private") }); val a=g.approve(ReadAction.CheckEquipment,true)!!; check(g.execute(a)==null && g.execute(a)==null && calls==1) }
    test("AI foreign approval denied") { val g=ReadGate(ReadAdapter { error("not called") }); val other=ReadGate(ReadAdapter { error("not called") }); check(other.execute(g.approve(ReadAction.ReviewRoute,true)!!)==null) }
    test("AI explicit approval and one use") { var calls=0; val g=ReadGate(ReadAdapter { calls++; ReadResult("fixture","test",null) }); check(g.approve(ReadAction.CheckEquipment,false)==null); val a=g.approve(ReadAction.FindArticle("компас"),true)!!; check(g.execute(a)?.text=="fixture" && g.execute(a)==null && calls==1) }
    test("AI revoked and superseded approvals") { val g=ReadGate(ReadAdapter { ReadResult("fixture","test",null) }); val a=g.approve(ReadAction.ReviewRoute,true)!!; g.revoke(); check(g.execute(a)==null); val b=g.approve(ReadAction.ReviewRoute,true)!!; val c=g.approve(ReadAction.CheckEquipment,true)!!; check(g.execute(b)==null && g.execute(c)!=null) }
    val now=1000L
    val weather=WeatherForecast("a",900,1100,"fixture","fixture",WeatherForecastPoint(950,temperatureC=0.0))
    test("weather valid zero and expiry boundary") { check(forecastMayServeWithoutRequest(weather,now)); check(!forecastMayServeWithoutRequest(weather,1100)); check(forecastCacheUsable(weather,1100)) }
    test("weather future and corrupt payload rejected") { check(!forecastCacheUsable(weather.copy(fetchedAt=1001),now)); check(!forecastCacheUsable(weather.copy(current=weather.current!!.copy(temperatureC=Double.NaN)),now)) }
    test("weather cache never regresses to older or stale") { check(forecastReplacementProblem(weather,weather.copy(fetchedAt=899),now)!=null); check(forecastReplacementProblem(weather,weather.copy(fetchedAt=950,validUntil=1000),now)!=null) }
    test("weather missing and upcoming samples distinguished") { check(weather.nearbySample(now,true)?.upcoming==false); check(weather.copy(current=null,hourly=listOf(WeatherForecastPoint(now+100,temperatureC=0.0))).nearbySample(now,true)?.upcoming==true); check(weather.copy(current=null,hourly=listOf(WeatherForecastPoint(now-1,temperatureC=0.0))).nearbySample(now,true)==null) }
    test("weather max payload and page order") { val points=(1L..500L).map { WeatherForecastPoint(it,temperatureC=0.0) }; check(forecastPayloadUsable(weather.copy(current=null,hourly=points))); check(!forecastPayloadUsable(weather.copy(hourly=points))); check(forecastPage(points,Int.MAX_VALUE).points==points.takeLast(8)) }
    println("MULTIMODULE_PASS=$count")
}
