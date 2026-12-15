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
    println("Field device policy: $passed scenarios passed")
}
