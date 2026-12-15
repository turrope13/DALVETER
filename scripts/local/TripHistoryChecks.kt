import ru.dikora.app.data.planner.*
import ru.dikora.app.data.journal.OutingStatus

fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) { body(); count++; println("PASS $name") }
    fun entry(id: String, title: String = "Проверить рюкзак", done: Boolean = false) = PlannerChecklistEntry(id,title,PlannerChecklistKind.TASK,done)
    val a = entry("a", "  Взять   ёмкость ")
    val b = entry("b", "Проверить фонарь",true)
    val rows = listOf(a,b,entry("c"),entry("c"),entry("", "Без ID"),entry("d"," "))
    fun plan(id: String="p", links: List<String> = listOf("o"), duration: Int = 60) = PlannerPlan(id,"План",PlannerTripType.REST,1000,duration,null,"","",PlannerStatus.PLANNED,emptyList(),emptyList(),links,1,1)
    fun outing(id: String="o", start: Long=1000, end: Long?=3601000, status: OutingStatus=OutingStatus.COMPLETED) = PlannerOutingSummary(id,"Выезд",start,status.label,completedAt=end)
    test("checklist normalization and search") { check(reviewChecklist(rows,"взять емкость",false).shown == listOf(a)) }
    test("checklist pending filter") { check(reviewChecklist(rows,"",true).shown == listOf(a)) }
    test("checklist completed retained in totals") { val r=reviewChecklist(rows,"фонарь",false); check(r.valid.size==2 && r.shown==listOf(b) && r.invalidCount==4) }
    test("checklist no match") { check(reviewChecklist(rows,"несуществующий",false).shown.isEmpty()) }
    test("ambiguous checklist mutation denied") { check(!canMutateChecklistEntry(rows,"c")) }
    test("blank or missing checklist ID denied") { check(!canMutateChecklistEntry(rows,"") && !canMutateChecklistEntry(rows,"missing")) }
    test("unique checklist entry accepted") { check(canMutateChecklistEntry(rows,"a")) }
    test("visible links deduplicated") { check(visiblePlannerOutings(plan(links=listOf("o","o")),listOf(outing())).size==1) }
    test("ambiguous live outing excluded") { check(visiblePlannerOutings(plan(),listOf(outing(),outing(end=4000))).isEmpty()) }
    test("blank live outing excluded") { check(visiblePlannerOutings(plan(links=listOf("")),listOf(outing(id=""))).isEmpty()) }
    test("exact duration") { val r=compareTripDuration(plan(),listOf(outing()))!!; check(r.actualMillis==3600000L && r.deltaMillis==0L) }
    test("longer duration") { check(compareTripDuration(plan(),listOf(outing(end=7201000)))!!.deltaMillis==3600000L) }
    test("shorter duration") { check(compareTripDuration(plan(),listOf(outing(end=1801000)))!!.deltaMillis == -1800000L) }
    test("active not compared") { check(compareTripDuration(plan(),listOf(outing(status=OutingStatus.ACTIVE)))==null) }
    test("missing end not compared") { check(compareTripDuration(plan(),listOf(outing(end=null)))==null) }
    test("negative interval not compared") { check(compareTripDuration(plan(),listOf(outing(end=999)))==null) }
    test("overflow interval not compared") { check(compareTripDuration(plan(),listOf(outing(start=Long.MIN_VALUE,end=Long.MAX_VALUE)))==null) }
    test("invalid planned duration") { check(compareTripDuration(plan(duration=0),listOf(outing()))==null) }
    test("multiple or repeated links not compared") { check(compareTripDuration(plan(links=listOf("o","x")),listOf(outing()))==null && compareTripDuration(plan(links=listOf("o","o")),listOf(outing()))==null) }
    test("aggregate selected cohort") { val r=summarizeTripDurations(listOf(plan(),plan("q",listOf("x"))),listOf(outing(),outing("x",end=7201000)),setOf("x")); check(r.compared==1 && r.longer==1 && r.shorter==0) }
    test("shared outing excluded even outside selected plans") { check(summarizeTripDurations(listOf(plan(),plan("q")),listOf(outing()),setOf("o")).compared==0) }
    test("duplicate plan ID excluded") { check(summarizeTripDurations(listOf(plan(),plan(links=listOf("x"))),listOf(outing()),setOf("o")).compared==0) }
    test("duplicate live IDs excluded from aggregate") { check(summarizeTripDurations(listOf(plan()),listOf(outing(),outing()),setOf("o")).compared==0) }
    println("$count trip history scenarios passed")
}
