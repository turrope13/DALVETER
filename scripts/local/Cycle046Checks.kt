import ru.dikora.app.data.planner.*
import ru.dikora.app.data.gear.*
import ru.dikora.app.ui.screens.*
import java.math.BigDecimal
import kotlin.random.Random

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit){block();passed++;println("PASS $name")}
    fun bd(s:String)=BigDecimal(s)
    val profile=TripResourceProfile(participants=2,costRate=bd("100"),fixedCost=bd("50"),reservePercent=10,budgetStock=bd("300"))
    fun budget(p:TripResourceProfile)=tripResourceInsights(1440,p)!!.single { it.kind==TripResourceKind.BUDGET }
    test("both cost parts known") { check(!profile.budgetIsPartial && budget(profile).state==TripResourceState.COVERED) }
    test("daily only partial") { val p=profile.copy(fixedCost=null);check(p.budgetIsPartial && budget(p).state==TripResourceState.PARTIAL_TARGET) }
    test("fixed only partial") { check(budget(profile.copy(costRate=null)).state==TripResourceState.PARTIAL_TARGET) }
    test("neither unknown") { val p=profile.copy(costRate=null,fixedCost=null);check(!p.budgetIsPartial && budget(p).state==TripResourceState.TARGET_UNKNOWN) }
    test("zero fixed cost explicit") { check(budget(profile.copy(fixedCost=bd("0"))).state==TripResourceState.COVERED) }
    test("zero daily cost explicit") { check(budget(profile.copy(costRate=bd("0"))).state==TripResourceState.COVERED) }
    test("partial target deficit lower bound") { val x=budget(profile.copy(fixedCost=null,budgetStock=bd("100")));check(x.state==TripResourceState.DEFICIT && x.partialTarget && x.deficit==bd("120.00")) }
    test("fixed partial deficit") { check(budget(profile.copy(costRate=null,budgetStock=bd("0"))).deficit==bd("55.00")) }
    test("partial stock unknown") { val x=budget(profile.copy(fixedCost=null,budgetStock=null));check(x.state==TripResourceState.STOCK_UNKNOWN && x.partialTarget) }
    test("partial target equal stock not covered") { check(budget(profile.copy(fixedCost=null,budgetStock=bd("220"))).state==TripResourceState.PARTIAL_TARGET) }
    test("complete target deficit") { val x=budget(profile.copy(budgetStock=bd("0")));check(!x.partialTarget && x.deficit==bd("275.00")) }
    test("water unchanged by partial budget") { val x=tripResourceInsights(1440,profile.copy(fixedCost=null,waterRate=bd("1"),waterStock=bd("3")))!!.first();check(x.state==TripResourceState.COVERED && !x.partialTarget) }
    val plan=PlannerPlan("p","Поездка в лес",PlannerTripType.REST,1000L,60,null,"Снаряжение","Ёлки",PlannerStatus.PREPARING,listOf("k"),emptyList(),emptyList(),0,0)
    fun item(id:String,qty:Int=1,cond:GearCondition=GearCondition.GOOD)=GearItem(id,id,GearCategory.CAMPING,GearDirection.UNIVERSAL,null,null,null,null,cond,null,qty,"","",0,0)
    val kit=GearKit("k","Комплект",listOf("a","b"),false)
    val state=PlannerGearPreparationState(true,true,false)
    val marks=mapOf(PlannerGearPreparationKey("p","a") to state,PlannerGearPreparationKey("p","b") to state)
    fun progress(kits:List<GearKit> = listOf(kit),items:List<GearItem> = listOf(item("a"),item("b")),states:Map<PlannerGearPreparationKey,PlannerGearPreparationState> = marks,p:PlannerPlan=plan)=PlannerPreparationIndex(kits,items,states).progress(p)
    test("complete marked stock") { val x=progress();check(x.percent==100 && !x.hasIncomplete) }
    test("zero stock blocks completion") { val x=progress(items=listOf(item("a",0),item("b")));check(x.missingGearCount==1 && x.percent==50 && x.hasIncomplete) }
    test("negative stock blocks completion") { check(progress(items=listOf(item("a",-1),item("b"))).missingGearCount==1) }
    test("repair flag not hidden by complete marks") { val x=progress(items=listOf(item("a",cond=GearCondition.REPAIR),item("b")));check(x.percent==100 && x.hasIncomplete && x.repairGearCount==1) }
    test("duplicates in inventory ambiguous") { check(progress(items=listOf(item("a"),item("a"),item("b"))).missingGearCount==1) }
    test("missing kit unknown") { check(progress(kits=emptyList()).percent==null) }
    test("duplicate kit unknown") { check(progress(kits=listOf(kit,kit)).unresolvedKitCount==1) }
    test("blank kit unresolved") { check(progress(kits=listOf(kit.copy(id="")),p=plan.copy(gearKitIds=listOf(""))).unresolvedKitCount==1) }
    test("shared item counted once") { check(progress(kits=listOf(kit,kit.copy(id="j")),p=plan.copy(gearKitIds=listOf("k","j"))).selectedGear==2) }
    test("extra selected included") { check(progress(items=listOf(item("a"),item("b"),item("c")),states=marks+(PlannerGearPreparationKey("p","c") to state.copy(isSelected=true))).selectedGear==3) }
    test("orphan flags not selection") { check(progress(states=marks+(PlannerGearPreparationKey("p","c") to state)).selectedGear==2) }
    test("other plan flags not counted") { check(progress(states=mapOf(PlannerGearPreparationKey("q","a") to state)).percent==0) }
    test("invalid checklist unknown") { val t=PlannerChecklistEntry("same","Задача",PlannerChecklistKind.TASK,true);check(progress(p=plan.copy(checklist=listOf(t,t))).percent==null) }
    test("empty checklist unknown") { check(progress(p=plan.copy(gearKitIds=emptyList())).percent==null) }
    test("search across fields and ё") { check(plannerMatchesQuery(plan,null,"елки лес")) }
    test("search place and title") { check(plannerMatchesQuery(plan,"Озеро","озеро поездка")) }
    test("search oversize rejects") { check(!plannerMatchesQuery(plan,null,"а".repeat(257))) }
    test("search punctuation only rejects") { check(!plannerMatchesQuery(plan,null,"!!!")) }
    test("index 10000 plans") { val index=PlannerPreparationIndex(listOf(kit),listOf(item("a"),item("b")),marks);repeat(10000){check(index.progress(plan.copy(id="p$it")).selectedGear==2)} }
    test("resource randomized oracle") { val r=Random(46);repeat(1000){val stock=r.nextInt(0,1000);val p=profile.copy(fixedCost=null,budgetStock=BigDecimal(stock));val x=budget(p);check(x.state==if(stock<220) TripResourceState.DEFICIT else TripResourceState.PARTIAL_TARGET)} }
    test("plan ties use stable identity order") { val a=plan.copy(id="a");val b=plan.copy(id="b");check(filterPlannerPlans(listOf(b,a),now=0).first.map { it.id }==listOf("a","b"));check(filterPlannerPlans(listOf(a,b),now=2000).second.map { it.id }==listOf("b","a")) }
    test("gear selection empty") { check(activePlannerGearItems(kit.copy(itemIds=emptyList()),listOf(item("a"))).isEmpty()) }
    test("gear selection excludes conflicts and blank identities") { check(activePlannerGearItems(kit.copy(itemIds=listOf("a","a","b","")),listOf(item("a"),item("a",2),item("b"),item(""))).map { it.id }==listOf("b")) }
    test("gear selection 10000 rows") { val rows=(1..10000).map { item("g$it") };val ids=(1..10000 step 2).map { "g$it" };check(activePlannerGearItems(kit.copy(itemIds=ids),rows).map { it.id }==ids) }
    test("nonoverlapping 10000 plans") { val rows=(1..10000).map { plan.copy(id="p$it",startsAt=it*3_600_000L) };val index=TripScheduleIndex(rows);check(rows.all { index.details(it.id)==TripScheduleInsight(0,emptyList()) }) }
    test("schedule conflict preview bounded") { val rows=(1..20).map { plan.copy(id="p$it") };val d=TripScheduleIndex(rows).details("p1")!!;check(d.conflictCount==19 && d.samples.size==5 && d.samples.none { it.id=="p1" }) }
    println("$passed cycle 046 scenarios passed")
}
