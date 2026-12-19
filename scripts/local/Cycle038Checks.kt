package cycle038
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.core.*
import kotlin.random.Random

fun main() {
    var passed=0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val s=PlannerTripLinkType.SAFETY_PLAN; val k=PlannerTripLinkType.KNOWLEDGE_ARTICLE
    fun l(p:String,t:String,type:PlannerTripLinkType=s)=PlannerTripLink(p,type,t)
    val original=listOf(l("p","a"),l("q","b"),l("p","book",k))
    test("unrelated safety plan is not a linked plan") { check(confirmedSafetyLink("r",original,listOf("a","b"))==false) }
    test("existing link resolves") { check(confirmedSafetyLink("p",original,listOf("a","b"))==true) }
    test("missing target not ready") { check(confirmedSafetyLink("p",original,listOf("b"))==false) }
    test("duplicate targets unknown") { check(confirmedSafetyLink("p",original,listOf("a","a"))==null) }
    test("unreadable links unknown") { check(confirmedSafetyLink("p",null,listOf("a"))==null) }
    test("unreadable safety unknown") { check(confirmedSafetyLink("p",original,null)==null) }
    test("blank plan unknown") { check(confirmedSafetyLink(" ",original,listOf("a"))==null) }
    test("blank target unknown") { check(confirmedSafetyLink("p",listOf(l("p"," ")),listOf(" "))==null) }
    test("two safety links unknown") { check(confirmedSafetyLink("p",original+l("p","c"),listOf("a","c"))==null) }
    test("duplicate identical safety link unknown") { check(confirmedSafetyLink("p",original+l("p","a"),listOf("a"))==null) }
    test("knowledge link does not count as safety") { check(confirmedSafetyLink("p",listOf(l("p","a",k)),listOf("a"))==false) }
    test("empty source known absence") { check(confirmedSafetyLink("p",emptyList(),emptyList())==false) }
    test("single-plan review scans stored links only once") {
        var reads = 0
        val rows = object : AbstractList<PlannerTripLink>() {
            override val size = 3000
            override fun get(index: Int): PlannerTripLink {
                reads++
                return if (index == size - 1) l("p", "a") else l("other$index", "book$index", k)
            }
        }
        check(confirmedSafetyLink("p", rows, listOf("a")) == true)
        println("Stored link reads: $reads")
        check(reads == rows.size)
    }
    test("single-plan result matches prior policy by independent filtering") {
        val rng = Random(501)
        repeat(600) {
            val owners = listOf("p", "q", "r", " ")
            val targets = listOf("a", "b", "c", " ")
            val rows = List(rng.nextInt(8)) { l(owners.random(rng), targets.random(rng), if (rng.nextBoolean()) s else k) }
            val ids = List(rng.nextInt(8)) { targets.random(rng) }
            val owner = owners.random(rng)
            val matching = rows.filter { it.planId == owner && it.type == s }
            val target = matching.singleOrNull()?.targetId?.takeUnless { it.isBlank() }
            val count = ids.count { it == target }
            val expected = when {
                owner.isBlank() -> null
                matching.isEmpty() -> false
                target == null || count > 1 -> null
                else -> count == 1
            }
            check(confirmedSafetyLink(owner, rows, ids) == expected)
        }
    }
    test("unique reverse owner") { check(TripLinkIndex(original).uniqueOwner(s,"a")=="p") }
    test("shared target never picks owner") { check(TripLinkIndex(original+l("q","a")).uniqueOwner(s,"a")==null) }
    test("conflicting owner not suggested") { check(TripLinkIndex(original+l("p","c")).uniqueOwner(s,"a")==null) }
    test("exact duplicate not suggested") { check(TripLinkIndex(original+l("p","a")).uniqueOwner(s,"a")==null) }
    test("blank owner rejected") { check(TripLinkIndex(listOf(l(" ","a"))).uniqueOwner(s,"a")==null) }
    test("blank target rejected") { check(TripLinkIndex(listOf(l("p"," "))).uniqueOwner(s," ")==null) }
    test("types isolated") { check(TripLinkIndex(original+l("q","a",k)).uniqueOwner(s,"a")=="p") }
    test("owner targets scoped by type") { check(TripLinkIndex(original).targets("p",k)==setOf("book")) }
    test("absent target") { check(TripLinkIndex(original).uniqueOwner(k,"missing")==null) }
    test("guarded replacement preserves other scopes") { val next=updateTripLinks(original,"p",s,"c",true,setOf("a"))!!; check(next.toSet()==setOf(l("p","c"),l("q","b"),l("p","book",k))) }
    test("stale replacement rejected") { check(updateTripLinks(original,"p",s,"c",true,setOf("old"))==null) }
    test("stale unlink rejected") { check(updateTripLinks(original,"p",s,"old",false,setOf("old"))==null) }
    test("new safety creation cannot replace current") { check(updateTripLinks(original,"p",s,"c",true,emptySet())==null) }
    test("new safety creation with empty scope") { check(updateTripLinks(original,"r",s,"c",true,emptySet())!!.contains(l("r","c"))) }
    test("knowledge addition preserves safety") { check(updateTripLinks(original,"p",k,"book2",true,setOf("book"))!!.containsAll(original)) }
    test("knowledge stale scope rejected") { check(updateTripLinks(original,"p",k,"book2",true,emptySet())==null) }
    test("valid unlink affects only link") { check(updateTripLinks(original,"p",s,"a",false,setOf("a"))!!.toSet()==original.drop(1).toSet()) }
    test("unrelated concurrent mutation survives") { val other=l("z","extra",k); check(updateTripLinks(original+other,"p",s,"c",true,setOf("a"))!!.contains(other)) }
    test("blank IDs rejected") { check(updateTripLinks(original," ",s,"c",true,null)==null); check(updateTripLinks(original,"p",s," ",true,null)==null) }
    test("length limit respected") { check(updateTripLinks(original,"p",s,"x".repeat(121),true,null)==null) }
    test("deterministic ordering") { check(updateTripLinks(original.reversed(),"p",s,"c",true,setOf("a"))==updateTripLinks(original,"p",s,"c",true,setOf("a"))) }
    test("old API behavior preserved") { check(updateTripLinks(original,"p",s,"c",true,null)!!.contains(l("p","c"))) }
    test("diagnostic distinguishes unavailable target source") { val r=inspectTripLinks(original,listOf("p","q"),null,listOf("book"),emptySet()); check(r.missingSafetyTargets==null && r.missingKnowledgeTargets==0) }
    test("diagnostic counts ambiguous targets") { check(inspectTripLinks(original,listOf("p","q"),listOf("a","a","b"),listOf("book"),emptySet()).ambiguousSafetyTargets==1) }
    test("diagnostic finds inactive knowledge") { check(inspectTripLinks(original,listOf("p","q"),listOf("a","b"),listOf("book"),setOf("book")).inactiveKnowledgeTargets==1) }
    test("review readiness not configured on unlinked") { val r=reviewExpedition(ExpeditionReviewInput(false,false,false,0,0,false,null,confirmedSafetyLink("r",original,listOf("a")),null));check(r.areas[ExpeditionArea.SAFETY]==ReviewState.NOT_CONFIGURED) }
    test("review unknown for duplicate targets") { val r=reviewExpedition(ExpeditionReviewInput(false,false,false,0,0,false,null,confirmedSafetyLink("p",original,listOf("a","a")),null));check(r.areas[ExpeditionArea.SAFETY]==ReviewState.UNKNOWN) }
    test("index random oracle 200 collections") { val rng=Random(38);repeat(200) { val rows=List(100){l("p${rng.nextInt(20)}","t${rng.nextInt(30)}",if(rng.nextBoolean())s else k)};val index=TripLinkIndex(rows);for(type in listOf(s,k))for(i in 0..30){val t="t$i";val expected=rows.filter{it.type==type&&it.targetId==t}.singleOrNull()?.takeIf{type!=s||rows.count{r->r.type==s&&r.planId==it.planId}==1}?.planId;check(index.uniqueOwner(type,t)==expected)} } }
    test("large index 10000 links") { val rows=List(10000){l("p$it","t$it",k)}; val index=TripLinkIndex(rows);rows.forEach { check(index.uniqueOwner(k,it.targetId)==it.planId) } }
    println("$passed scenarios passed")
}
