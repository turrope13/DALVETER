import ru.dikora.app.data.core.*
import kotlin.math.abs
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    test("NWS example 0 F and 15 mph") { check(abs(huntingWindChill(-32.0/1.8,15.0*1609.344/3600.0)!!*1.8+32.0+19.0)<0.6) }
    test("wind chill invalid input and formula domain") { for (t in listOf(Double.NaN,Double.POSITIVE_INFINITY,-71.0,11.0)) check(huntingWindChill(t,5.0)==null); for(v in listOf(-1.0,0.0,1.0,51.0,Double.NaN)) check(huntingWindChill(-10.0,v)==null) }
    test("wind chill monotonic at fixed temperature") { for(t in -60..0) { val values=(2..50).map { huntingWindChill(t.toDouble(),it.toDouble())!! }; check(values.zipWithNext().all { (a,b)-> b<a }) } }
    test("pressure rising falling and stable") { check(fieldPressureChange(1000.0,1003.0,180)==FieldPressureChange(3.0,1.0,PressureDirection.RISING)); check(fieldPressureChange(1000.0,998.0,60)?.direction==PressureDirection.FALLING); check(fieldPressureChange(1000.0,1000.5,60)?.direction==PressureDirection.LITTLE_CHANGE) }
    test("pressure rejects invalid data") { for(m in listOf(0,14,1441)) check(fieldPressureChange(1000.0,1001.0,m)==null);check(fieldPressureChange(Double.NaN,1000.0,60)==null);check(fieldPressureChange(1000.0,1101.0,60)==null) }
    test("pressure boundary and units") { check(fieldPressureChange(1000.0,1001.0,15)?.perHourHpa==4.0);check(fieldPressureChange(1000.0,999.0,60)?.direction==PressureDirection.FALLING) }
    test("checklist empty complete and partial") { val all=HuntingPreparationItem.entries.toSet();check(reviewHuntingPreparation(emptySet())==HuntingPreparationReview(0,3,0,7));check(reviewHuntingPreparation(all)==HuntingPreparationReview(3,3,7,7));check(reviewHuntingPreparation(setOf(HuntingPreparationItem.POWER,HuntingPreparationItem.DOCUMENTS))==HuntingPreparationReview(1,3,1,7)) }
    test("all checklist combinations") { val items=HuntingPreparationItem.entries; for(mask in 0 until (1 shl items.size)) { val selected=items.filterIndexed { i,_->mask and (1 shl i)!=0 }.toSet();val r=reviewHuntingPreparation(selected);check(r.checkedLegal+r.checkedSafety==selected.size && r.checkedLegal<=r.totalLegal && r.checkedSafety<=r.totalSafety) } }
    test("rescue brief marks manual and unknown age") { val s=fieldRescueBrief(55.75,37.62,null)!!;check(s.contains("55.750000, 37.620000") && s.contains("неизвестен") && s.contains("112") && s.contains("вручную")) }
    test("rescue brief age and coordinate boundaries") { check(fieldRescueBrief(-90.0,180.0,10)!!.contains("10 мин"));for(a in listOf(-1,10081))check(fieldRescueBrief(55.0,37.0,a)==null);check(fieldRescueBrief(91.0,0.0,0)==null);check(fieldRescueBrief(0.0,Double.NaN,0)==null) }
    test("random pressure rate invariants") { val rng=Random(65);repeat(10000){val a=rng.nextDouble(300.0,1100.0);val b=rng.nextDouble(300.0,1100.0);val t=rng.nextInt(15,1441);val r=fieldPressureChange(a,b,t)!!;check(abs(r.perHourHpa*t/60-(b-a))<1e-9)} }
    println("Hunting field tools: $passed scenarios passed")
}
