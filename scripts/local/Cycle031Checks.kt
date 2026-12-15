import ru.dikora.app.data.map.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.backup.*
import ru.dikora.app.data.core.*
import ru.dikora.app.data.ai.AiFollowUpPolicy
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.IOException
import kotlin.random.Random

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    fun denied(block: () -> Unit) { check(runCatching(block).isFailure) }
    val links = mapOf("p" to "r", "old" to "r", "q" to "missing", "lost" to "gone")
    val routes = listOf("r")
    val plans = listOf("p", "q")
    val candidates = routeLinkRepairCandidates(links, routes, plans)
    fun find(id: String) = candidates.single { it.planId == id }
    test("missing owner") { check(find("old").reason == RouteLinkRepairReason.MISSING_PLAN) }
    test("missing route") { check(find("q").reason == RouteLinkRepairReason.MISSING_ROUTE) }
    test("both absent") { check(find("lost").reason == RouteLinkRepairReason.BOTH_MISSING) }
    test("valid link excluded") { check(candidates.none { it.planId == "p" }) }
    test("unavailable owner source denies repair") { check(routeLinkRepairCandidates(links, routes, null).isEmpty()) }
    test("blank owner source denies repair") { check(routeLinkRepairCandidates(links, routes, plans + " ").isEmpty()) }
    test("blank route source denies repair") { check(routeLinkRepairCandidates(links, routes + " ", plans).isEmpty()) }
    test("ambiguous owner excluded") { check(routeLinkRepairCandidates(links, routes, plans + "q").none { it.planId == "q" }) }
    test("ambiguous route excluded") { check(routeLinkRepairCandidates(links, routes + "r", plans).none { it.planId == "old" }) }
    test("blank link excluded") { check(routeLinkRepairCandidates(mapOf("" to "r", "p" to ""), routes, plans).isEmpty()) }
    test("shared valid routes allowed") { check(routeLinkRepairCandidates(mapOf("p" to "r", "q" to "r"), routes, plans).isEmpty()) }
    test("stable candidate accepted") { check(canRepairRouteLink(find("q"), links, routes, plans)) }
    test("changed link denied") { check(!canRepairRouteLink(find("q"), links + ("q" to "new"), routes, plans)) }
    test("recovered route denied") { check(!canRepairRouteLink(find("q"), links, routes + "missing", plans)) }
    test("recovered plan denied") { check(!canRepairRouteLink(find("old"), links, routes, plans + "old")) }
    test("changed reason denied") { check(!canRepairRouteLink(find("lost"), links, routes + "gone", plans)) }
    test("already removed link denied") { check(!canRepairRouteLink(find("q"), links - "q", routes, plans)) }
    test("unrelated link change not overwritten") { check(canRepairRouteLink(find("q"), links + ("another" to "r"), routes, plans)) }
    test("repair order deterministic") { check(candidates == routeLinkRepairCandidates(links.entries.reversed().associate { it.key to it.value }, routes, plans)) }
    test("random candidates agree with independent count") {
        val random = Random(31)
        repeat(300) {
            val p = List(25) { "p${random.nextInt(35)}" }; val r = List(25) { "r${random.nextInt(35)}" }
            val l = (0..34).associate { "p$it" to "r${random.nextInt(35)}" }
            val expected = l.filter { (a,b) -> p.count { it == a } <= 1 && r.count { it == b } <= 1 && (a !in p || b !in r) }.keys
            check(routeLinkRepairCandidates(l,r,p).map { it.planId }.toSet() == expected)
        }
    }
    val plan = PlannerPlan("p", "Plan", PlannerTripType.REST, 1000, 60, null, "note", "goal", PlannerStatus.PLANNED, emptyList(), emptyList(), listOf("a","b","a"), 1, 2)
    test("unlink only selected reference") { check(unlinkOutingReference(plan,plan,"a") == plan.copy(linkedOutingIds=listOf("b"))) }
    test("unlink preserves order and metadata") { check(unlinkOutingReference(plan,plan,"b") == plan.copy(linkedOutingIds=listOf("a","a"))) }
    test("unlink rejects changed plan") { denied { unlinkOutingReference(plan.copy(updatedAt=3),plan,"a") } }
    test("unlink rejects unknown ID") { denied { unlinkOutingReference(plan,plan,"c") } }
    test("unlink rejects blank ID") { denied { unlinkOutingReference(plan,plan,"") } }
    test("zip exact size and EOF") { val r=ZipStreamReader(ByteArrayInputStream(byteArrayOf(1,2)),2); check(r.read()==1 && r.read()==2 && r.read()==-1) }
    test("zip single overrun terminal") { val r=ZipStreamReader(ByteArrayInputStream(byteArrayOf(1,2)),1);check(r.read()==1); denied {r.read()};denied {r.read()} }
    test("zip bulk overrun terminal") { val r=ZipStreamReader(ByteArrayInputStream(byteArrayOf(1,2,3)),2);denied {r.read(ByteArray(3),0,3)};denied {r.read()} }
    test("zip pushback not charged twice") { val r=ZipStreamReader(ByteArrayInputStream(byteArrayOf(1,2)),2); val b=ByteArray(2);check(r.readExact(b));r.unread(b,0,2);check(r.readExact(b)&&r.read()==-1) }
    test("zip stalled stream terminal") { val r=ZipStreamReader(object:InputStream(){override fun read()=1;override fun read(b:ByteArray,o:Int,l:Int)=0});denied {r.read(ByteArray(1),0,1)};denied {r.read()} }
    test("zip invalid byte terminal") { val r=ZipStreamReader(object:InputStream(){override fun read()=256});denied {r.read()};denied {r.read()} }
    test("zip IOException terminal") { var attempts=0;val r=ZipStreamReader(object:InputStream(){override fun read():Int {attempts++;throw IOException("test")}});denied {r.read()};denied {r.read()};check(attempts==1) }
    test("zip metadata limits") { val budget=ZipMetadataBudget(5);check(budget.consume(2,3)&&!budget.consume(1)&&!budget.consume(-1)) }
    fun storage(bytes:Long, complete:Boolean=true) = LocalStorageUsage(bytes,1,1,0,complete)
    test("storage overflow counted as incomplete") { val r=summarizeStorageUsage(listOf(storage(Long.MAX_VALUE),storage(1)));check(!r.complete&&r.incompleteRoots==1&&r.observedBytes==Long.MAX_VALUE) }
    test("storage negative counted incomplete") { val r=summarizeStorageUsage(listOf(storage(-1),storage(2)));check(!r.complete&&r.incompleteRoots==1&&r.observedBytes==2L) }
    test("storage no double counting partial invalid root") { check(summarizeStorageUsage(listOf(storage(-1,false))).incompleteRoots==1) }
    test("storage normal sum") { check(summarizeStorageUsage(listOf(storage(2),storage(3)))==StorageUsageSummary(5,true,0)) }
    test("storage empty unknown") { check(!summarizeStorageUsage(emptyList()).complete) }
    val history=listOf("Моя поездка на озеро")
    for (q in listOf("забудь это", "стоп, а это?", "не учитывай это", "новая тема: расскажи об этом", "другая тема, что там?", "не продолжай это", "не надо об этом", "хватит об этом")) {
        test("AI reset: $q") { check(AiFollowUpPolicy.previousTopic(q,history)==null) }
    }
    test("AI prior reset not inherited") { check(AiFollowUpPolicy.previousTopic("что там?", listOf("забудь мой журнал"))==null) }
    test("AI genuine follow-up retained") { check(AiFollowUpPolicy.previousTopic("расскажи подробнее",history)!=null) }
    test("AI quantity question not a reset") { check(AiFollowUpPolicy.previousTopic("хватит ли ее?",history)!=null) }
    test("AI question about necessity not a reset") { check(AiFollowUpPolicy.previousTopic("не нужно ли ее проверить?",history)!=null) }
    test("AI explicit object reference retained") { check(AiFollowUpPolicy.previousTopic("что там?",history)!=null) }
    println("$count cycle 031 scenarios passed")
}
