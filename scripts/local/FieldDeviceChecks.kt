import ru.dikora.app.data.core.*
import kotlin.math.abs
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    test("battery scale and cable state") { check(fieldBatteryReading(43,50,0)==FieldBatteryReading(86,false)); check(fieldBatteryReading(1,3,2)==FieldBatteryReading(33,true));check(fieldBatteryReading(50,100,null)==FieldBatteryReading(50,null));check(fieldBatteryReading(50,100,-1)==FieldBatteryReading(50,null)) }
    test("invalid extras") { check(fieldBatteryReading(-1,100,0)==null);check(fieldBatteryReading(1,0,0)==null);check(fieldBatteryReading(101,100,0)==null);check(fieldBatteryReading(Int.MAX_VALUE,Int.MAX_VALUE,0)?.percent==100) }
    test("runtime conservative rounding") { val r=estimateFieldBatteryRuntime(80,70,60,20,true)!!;check(r.drainPercentPerHour==11.0 && r.minutesToReserve==267L && !r.alreadyAtReserve) }
    test("reserve reached") { for(c in 0..20) { val r=estimateFieldBatteryRuntime(80,c,60,20,true)!!;check(r.minutesToReserve==0L && r.alreadyAtReserve) };check(estimateFieldBatteryRuntime(80,21,60,20,true)?.minutesToReserve==0L) }
    test("charging or tiny drop refuses estimate") { check(estimateFieldBatteryRuntime(80,70,60,20,false)==null);for(c in 79..100)check(estimateFieldBatteryRuntime(80,c,60,20,true)==null) }
    test("invalid ranges and durations") { for(t in listOf(0,29,1441,Int.MAX_VALUE))check(estimateFieldBatteryRuntime(80,70,t,20,true)==null);check(estimateFieldBatteryRuntime(101,70,60,20,true)==null);check(estimateFieldBatteryRuntime(80,-1,60,20,true)==null);check(estimateFieldBatteryRuntime(80,70,60,101,true)==null) }
    test("random projection invariants") { val rng=Random(72);repeat(10000){val a=rng.nextInt(2,101);val b=rng.nextInt(0,a-1);val t=rng.nextInt(30,1441);val reserve=rng.nextInt(0,101);val r=estimateFieldBatteryRuntime(a,b,t,reserve,true)!!;check(r.minutesToReserve>=0 && r.drainPercentPerHour.isFinite());check(r.minutesToReserve <= (b-reserve).coerceAtLeast(0)*t.toDouble()/(a-b));check(abs(r.drainPercentPerHour*t/60-(a-b+1))<1e-10)} }
    fun reading(percent: Int, plugged: Boolean? = false) = FieldBatteryReading(percent, plugged)
    fun issue(a: FieldBatteryReading?, b: FieldBatteryReading?, minutes: Int = 60,
        reserve: Int = 20, confirmed: Boolean = true) =
        (fieldBatteryForecast(a,b,minutes,reserve,confirmed) as FieldBatteryForecast.Unavailable).reason
    test("forecast distinguishes missing and invalid values") {
        check(issue(null, reading(70)) == FieldBatteryForecastIssue.MISSING_READING)
        check(issue(reading(101), reading(70), 0, -1) == FieldBatteryForecastIssue.INVALID_CHARGE)
        check(issue(reading(80), reading(70), 0, -1) == FieldBatteryForecastIssue.INVALID_RESERVE)
        check(issue(reading(80), reading(70), 29) == FieldBatteryForecastIssue.INVALID_INTERVAL)
    }
    test("external power takes precedence over unknown power") {
        check(issue(reading(80,null), reading(70,true)) == FieldBatteryForecastIssue.EXTERNAL_POWER)
        check(issue(reading(80,true), reading(70,null)) == FieldBatteryForecastIssue.EXTERNAL_POWER)
        check(issue(reading(80,null), reading(70)) == FieldBatteryForecastIssue.UNKNOWN_POWER)
    }
    test("forecast refuses interrupted and insufficient discharge") {
        check(issue(reading(80), reading(70), confirmed = false) == FieldBatteryForecastIssue.INTERRUPTED_DISCHARGE)
        check(issue(reading(70), reading(80)) == FieldBatteryForecastIssue.CHARGE_INCREASED)
        check(issue(reading(80), reading(79)) == FieldBatteryForecastIssue.INSUFFICIENT_DROP)
    }
    test("forecast accepts charge and reserve boundaries conservatively") {
        val zero = fieldBatteryForecast(reading(100), reading(0), 30, 0, true) as FieldBatteryForecast.Available
        check(zero.estimate.alreadyAtReserve && zero.estimate.minutesToReserve == 0L)
        val full = fieldBatteryForecast(reading(100), reading(98), 30, 100, true) as FieldBatteryForecast.Available
        check(full.estimate.alreadyAtReserve && full.estimate.minutesToReserve == 0L)
        val fraction = fieldBatteryForecast(reading(80), reading(70), 60, 20, true) as FieldBatteryForecast.Available
        check(fraction.estimate.minutesToReserve == 267L)
    }
    test("manual confirmation is required and forecast matches existing estimator") {
        check(fieldManualBatteryForecast(80,70,60,20,false) ==
            FieldBatteryForecast.Unavailable(FieldBatteryForecastIssue.INTERRUPTED_DISCHARGE))
        check(fieldManualBatteryForecast(null,70,60,20,true) ==
            FieldBatteryForecast.Unavailable(FieldBatteryForecastIssue.MISSING_READING))
        for (start in listOf(50,80,100)) for (end in listOf(0,20,40)) {
            val result = fieldManualBatteryForecast(start,end,60,20,true) as FieldBatteryForecast.Available
            check(result.estimate == estimateFieldBatteryRuntime(start,end,60,20,true))
        }
    }
    test("exact integer floor at all charge and reserve boundaries") {
        for (start in 2..100) for (end in 0..start-2) for (reserve in 0..100) {
            for (minutes in listOf(30, 60, 1439, 1440)) {
                val r = requireNotNull(estimateFieldBatteryRuntime(start,end,minutes,reserve,true))
                val numerator = (end-reserve-1).coerceAtLeast(0).toLong()*minutes
                val denominator = start-end+1L
                check(r.minutesToReserve*denominator <= numerator)
                check((r.minutesToReserve+1)*denominator > numerator)
                check(r.alreadyAtReserve == (end<=reserve))
            }
        }
    }
    test("invalid extreme integers cannot enter arithmetic") {
        for (bad in listOf(Int.MIN_VALUE,Int.MAX_VALUE)) {
            check(estimateFieldBatteryRuntime(bad,70,60,20,true)==null)
            check(estimateFieldBatteryRuntime(80,bad,60,20,true)==null)
            check(estimateFieldBatteryRuntime(80,70,bad,20,true)==null)
            check(estimateFieldBatteryRuntime(80,70,60,bad,true)==null)
        }
    }
    println("Field device policy: $passed scenarios passed")
}
