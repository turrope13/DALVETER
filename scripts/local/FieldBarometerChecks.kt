import ru.dikora.app.data.core.*
import kotlin.math.abs
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    test("reference pressure and lower higher readings") {
        check(estimateFieldPressureAltitude(1013.25, 1013.25) == 0.0)
        check(estimateFieldPressureAltitude(900.0, 1013.25)!! in 980.0..1000.0)
        check(estimateFieldPressureAltitude(1050.0, 1013.25)!! < 0.0)
    }
    test("relative change and reverse sign") {
        val d = estimateFieldPressureAltitudeChange(1000.0, 990.0, 1013.25)!!
        check(d in 80.0..90.0)
        check(d == -estimateFieldPressureAltitudeChange(990.0, 1000.0, 1013.25)!!)
        check(estimateFieldPressureAltitudeChange(1000.0, 1000.0, 1013.25) == 0.0)
    }
    test("invalid pressure and reference") {
        for (p in listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, 299.0, 1101.0)) check(estimateFieldPressureAltitude(p, 1013.25) == null)
        for (p in listOf(Double.NaN, Double.NEGATIVE_INFINITY, 0.0, 869.0, 1086.0)) check(estimateFieldPressureAltitude(1000.0, p) == null)
        check(estimateFieldPressureAltitudeChange(999.0, -1.0, 1013.25) == null)
    }
    test("monotone finite pressure altitude") {
        val rows=(300..1100).map { estimateFieldPressureAltitude(it.toDouble(),1013.25)!! }
        check(rows.all { it.isFinite() } && rows.zipWithNext().all { (a,b) -> a > b })
    }
    test("fresh reliable events and strict timeout") {
        val start=42L; val end=start+FIELD_PRESSURE_TIMEOUT_MILLIS*1_000_000L
        for (a in 1..3) check(isUsableFieldPressure(1000.0,a,start,start,end-1))
        check(!isUsableFieldPressure(1000.0,3,start,start,end))
        check(!isUsableFieldPressure(1000.0,3,start-1,start,end-1))
        check(!isUsableFieldPressure(1000.0,3,start+1,start,start))
    }
    test("unreliable and invalid samples") {
        for(a in listOf(-1,0,4,Int.MAX_VALUE)) check(!isUsableFieldPressure(1000.0,a,1,1,1))
        check(!isUsableFieldPressure(Double.NaN,3,1,1,1))
        check(!isUsableFieldPressure(300.0,3,-1,-1,0))
        check(isUsableFieldPressure(1100.0,3,Long.MAX_VALUE,Long.MAX_VALUE,Long.MAX_VALUE))
        check(!isUsableFieldPressure(1000.0,3,0,0,Long.MAX_VALUE))
    }
    test("10000 seeded altitude difference invariants") {
        val rng=Random(79)
        repeat(10000) {
            val a=rng.nextDouble(300.0,1100.0); val b=rng.nextDouble(300.0,1100.0); val c=rng.nextDouble(870.0,1085.0)
            val d=estimateFieldPressureAltitudeChange(a,b,c)!!
            check(d.isFinite() && (if(a>b) d>0 else d<0))
            check(abs(d+estimateFieldPressureAltitudeChange(b,a,c)!!)<1e-10)
        }
    }
    println("Field barometer: $passed scenarios passed")
}
