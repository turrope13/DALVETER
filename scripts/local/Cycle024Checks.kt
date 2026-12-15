import ru.dikora.app.data.planner.*
import java.math.BigDecimal
import kotlin.random.Random
fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    fun plan(id: String, start: Long, duration: Int = 60, status: PlannerStatus = PlannerStatus.PLANNED) =
        PlannerPlan(id, "Поездка $id", PlannerTripType.REST, start, duration, null, "", "", status, emptyList(), emptyList(), emptyList(), 0, 0)
    val hour = 3_600_000L
    test("overlap symmetric") { val x = TripScheduleIndex(listOf(plan("a",0),plan("b",hour/2))); check(x.conflictCount("a")==1 && x.conflictCount("b")==1) }
    test("touching boundaries are separate") { val x = TripScheduleIndex(listOf(plan("a",0),plan("b",hour))); check(x.conflictCount("a")==0 && x.conflictCount("b")==0) }
    test("identical time") { check(TripScheduleIndex(listOf(plan("a",0),plan("b",0))).conflictCount("a")==1) }
    test("nested intervals") { val x=TripScheduleIndex(listOf(plan("a",0,180),plan("b",hour),plan("c",2*hour))); check(x.conflictCount("a")==2 && x.conflictCount("b")==1) }
    test("excluded statuses") { val x=TripScheduleIndex(listOf(plan("a",0),plan("b",0,status=PlannerStatus.CANCELLED),plan("c",0,status=PlannerStatus.COMPLETED),plan("d",0,status=PlannerStatus.DRAFT))); check(x.conflictCount("a")==0 && x.conflictCount("b")==null && x.conflictCount("c")==null && x.conflictCount("d")==null) }
    test("active preparation and progress") { val x=TripScheduleIndex(listOf(plan("a",0,status=PlannerStatus.PREPARING),plan("b",0,status=PlannerStatus.IN_PROGRESS))); check(x.conflictCount("a")==1) }
    test("ambiguous ids") { val x=TripScheduleIndex(listOf(plan("a",0),plan("a",hour),plan("b",0))); check(x.conflictCount("a")==null && x.conflictCount("b")==0) }
    test("blank id invalid") { check(TripScheduleIndex(listOf(plan("",0))).conflictCount("")==null) }
    test("overflow invalid") { check(TripScheduleIndex(listOf(plan("a",Long.MAX_VALUE))).conflictCount("a")==null) }
    test("duration invalid") { check(TripScheduleIndex(listOf(plan("a",0,0),plan("b",0,525601))).conflictCount("a")==null) }
    test("negative epoch supported") { check(TripScheduleIndex(listOf(plan("a",Long.MIN_VALUE),plan("b",Long.MIN_VALUE+1))).conflictCount("a")==1) }
    test("missing plan") { check(TripScheduleIndex(emptyList()).details("missing")==null) }
    test("details sorted and bounded") { val x=TripScheduleIndex((0..10).reversed().map { plan(it.toString(), it*100L) }); val d=checkNotNull(x.details("0")); check(d.conflictCount==10 && d.samples.map{it.id}==listOf("1","2","3","4","5")) }
    test("large index 10000 plans") { val x=TripScheduleIndex((0..9999).map { plan(it.toString(),it*hour) }); check((0..9999).all { x.conflictCount(it.toString())==0 }) }
    test("random schedule oracle") { val r=Random(24); repeat(30) { val ps=(0..99).map { plan(it.toString(),r.nextLong(-10000000,10000000),r.nextInt(1,120)) }; val index=TripScheduleIndex(ps); ps.forEach { a -> val expected=ps.count { b -> a.id!=b.id && a.startsAt<b.startsAt+b.durationMinutes*60000L && b.startsAt<a.startsAt+a.durationMinutes*60000L }; check(index.conflictCount(a.id)==expected); check(index.details(a.id)!!.samples.size==minOf(expected,5)) } } }
    fun bd(x:String)=BigDecimal(x)
    val p=TripResourceProfile(participants=2,waterRate=bd("3"),foodRate=bd("1"),costRate=bd("100"),reservePercent=10,waterStock=bd("5"),foodStock=bd("2.2"),budgetStock=bd("300"),fixedCost=bd("50"))
    fun state(p:TripResourceProfile,k:TripResourceKind)=tripResourceInsights(1440,p)!!.single { it.kind==k }
    test("water deficit exact") { val x=state(p,TripResourceKind.WATER); check(x.state==TripResourceState.DEFICIT && x.deficit==bd("1.60")) }
    test("food equal target") { check(state(p,TripResourceKind.FOOD).state==TripResourceState.COVERED) }
    test("budget surplus") { check(state(p,TripResourceKind.BUDGET).state==TripResourceState.COVERED) }
    test("fixed cost included") { check(state(p.copy(budgetStock=bd("250")),TripResourceKind.BUDGET).deficit==bd("25.00")) }
    test("missing target not zero") { check(state(p.copy(waterRate=null),TripResourceKind.WATER).state==TripResourceState.TARGET_UNKNOWN) }
    test("missing stock not zero") { check(state(p.copy(waterStock=null),TripResourceKind.WATER).state==TripResourceState.STOCK_UNKNOWN) }
    test("explicit zero stock") { check(state(p.copy(waterStock=bd("0"),waterRate=bd("3")),TripResourceKind.WATER).deficit==bd("6.60")) }
    test("explicit zero goal") { check(state(p.copy(waterRate=bd("0"),waterStock=bd("0")),TripResourceKind.WATER).state==TripResourceState.COVERED) }
    test("no profile") { check(tripResourceInsights(1440,null)==null) }
    test("invalid profile") { check(tripResourceInsights(1440,p.copy(participants=0))==null) }
    test("invalid duration") { check(tripResourceInsights(0,p)==null) }
    println("$passed cycle 024 schedule/resource scenarios passed")
}
