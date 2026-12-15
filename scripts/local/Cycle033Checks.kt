package cycle033
import ru.dikora.app.data.core.*
import ru.dikora.app.data.gear.*
import kotlin.random.Random
private fun item(id: String) = GearItem(id,"Предмет $id",GearCategory.OTHER,GearDirection.UNIVERSAL,null,null,null,null,GearCondition.GOOD,null,1,"","",1,1)
private fun kit(id: String, vararg refs: String) = GearKit(id,"Комплект $id",refs.toList(),false)
fun main() {
    var count=0
    fun test(name: String, ok:Boolean) { check(ok) { name }; count++; println("PASS $name") }
    fun rejected(block:()->Unit)=runCatching(block).isFailure
    val k=kit("a","b","c")
    val token=k.editorToken()
    test("token deterministic",token==k.copy().editorToken())
    test("token SHA256 length",token.matches(Regex("[0-9a-f]{64}")))
    test("ID changes token",k.copy(id="other").editorToken()!=token)
    test("name changes token",k.copy(name="другое").editorToken()!=token)
    test("built-in changes token",k.copy(isBuiltIn=true).editorToken()!=token)
    test("membership changes token",k.copy(itemIds=listOf("b")).editorToken()!=token)
    test("membership order changes token",k.copy(itemIds=listOf("c","b")).editorToken()!=token)
    test("duplicate membership changes token",k.copy(itemIds=listOf("b","c","c")).editorToken()!=token)
    test("delimiters unambiguous",kit("x","ab","c").editorToken()!=kit("x","a","bc").editorToken())
    test("surrogate code units preserved",kit("x","\uD800").editorToken()!=kit("x","\uD801").editorToken())
    test("empty membership distinguishable",kit("x").editorToken()!=kit("x","").editorToken())
    test("current kit edit",!rejected{verifyGearKitEdit(k,token)})
    test("stale kit edit rejected",rejected{verifyGearKitEdit(k.copy(name="updated"),token)})
    test("deleted kit edit rejected",rejected{verifyGearKitEdit(null,token)})
    test("new kit allowed",!rejected{verifyGearKitEdit(null,null)})
    val a=item("b"); val membership=listOf(k)
    test("current item deletion allowed",!rejected{verifyGearItemDeletion(a,a,membership,membership)})
    test("updated item deletion rejected",rejected{verifyGearItemDeletion(a.copy(quantity=2),a,membership,membership)})
    test("new membership rejected",rejected{verifyGearItemDeletion(a,a,membership+kit("another","b"),membership)})
    test("removed membership rejected",rejected{verifyGearItemDeletion(a,a,emptyList(),membership)})
    test("updated membership rejected",rejected{verifyGearItemDeletion(a,a,listOf(k.copy(name="new")),membership)})
    test("compatibility without snapshot",!rejected{verifyGearItemDeletion(a,null,membership,null)})
    val many=(1..101).toList()
    test("first page bounded",gearPage(many,0).rows==many.take(30))
    test("middle page",gearPage(many,1).rows==(31..60).toList())
    test("last page",gearPage(many,3).rows==(91..101).toList())
    test("clamp maximum",gearPage(many,Int.MAX_VALUE).page==3)
    test("clamp minimum",gearPage(many,Int.MIN_VALUE).page==0)
    test("empty page safe",gearPage(emptyList<Int>(),999)==GearPage(emptyList<Int>(),0,1))
    test("exact boundary",gearPage((1..60).toList(),99).pageCount==2)
    test("invalid page size rejected",rejected{gearPage(many,0,0)})
    test("oversized page size rejected",rejected{gearPage(many,0,101)})
    test("full page coverage",(0..3).flatMap{gearPage(many,it).rows}==many)
    val inventory=(1..200).map{item("$it")}
    test("late record search",gearPage(filterGear(inventory,"предмет 199"),0).rows.single().id=="199")
    val report=inspectGearPlanRows(listOf("a","a","b",""),listOf("k" to listOf("a","b","missing","missing",""),"dup" to listOf("b"),"dup" to emptyList(),"" to emptyList(),"empty" to emptyList()),listOf("p" to listOf("k","dup","missing","missing"),"q" to listOf("empty"),"dupp" to listOf("missing"),"dupp" to emptyList(),"" to listOf("missing")))
    test("duplicate item identity counted",report.ambiguousItemIds==1)
    test("duplicate kit identity counted",report.ambiguousKitIds==1)
    test("duplicate plan identity counted",report.ambiguousPlanIds==1)
    test("blank owners counted",report.invalidOwnerRows==3)
    test("missing items distinct per owner",report.missingItemReferences==2L)
    test("ambiguous item link distinct from missing",report.ambiguousItemReferences==1L)
    test("missing kits exclude conflicting owner",report.missingKitReferences==1L)
    test("ambiguous kit link distinct from missing",report.ambiguousKitReferences==1L)
    test("affected unique plans",report.affectedPlans==1)
    test("empty unique kits",report.emptyKits==1)
    test("repeated links counted",report.repeatedReferences==2L)
    val unknown=inspectGearPlanRows(listOf("a"),listOf("k" to listOf("a")),null)
    test("unknown planner not zero",unknown.missingKitReferences==null && unknown.ambiguousPlanIds==null && unknown.ambiguousKitReferences==null && unknown.affectedPlans==null)
    val clean=inspectGearPlanRows(listOf("a"),listOf("k" to listOf("a")),listOf("p" to listOf("k")))
    test("clean references",clean.missingItemReferences==0L && clean.missingKitReferences==0L && clean.affectedPlans==0)
    test("empty planner known",inspectGearPlanRows(emptyList(),emptyList(),emptyList()).ambiguousPlanIds==0)
    val random=Random(33)
    repeat(200) {
        val ids=List(random.nextInt(100)){random.nextInt(25).toString()}
        val rows=List(random.nextInt(30)){random.nextInt(20).toString() to List(random.nextInt(20)){random.nextInt(30).toString()}}
        val actual=inspectGearPlanRows(ids,rows,null)
        val unique=rows.filter{ row->rows.count{it.first==row.first}==1 }
        check(actual.missingItemReferences==unique.sumOf{(_,refs)->refs.distinct().count{it !in ids}.toLong()})
        check(actual.ambiguousItemReferences==unique.sumOf{(_,refs)->refs.distinct().count{ref->ids.count{it==ref}>1}.toLong()})
    }
    test("200 randomized integrity cases",true)
    val big=inspectGearPlanRows((1..10000).map{it.toString()},(1..10000).map{"k$it" to listOf(it.toString())},(1..10000).map{"p$it" to listOf("k$it")})
    test("10k linked records",big.missingItemReferences==0L && big.missingKitReferences==0L && big.affectedPlans==0)
    val duplicate=a.copy(name="другое")
    val reviewed=reviewOfflineRecords(listOf(a,a,duplicate,item("z"),item(""))){it.id}
    test("AI conflicting items excluded",reviewed.records==listOf(item("z")) && reviewed.conflictCount==1 && reviewed.blankCount==1)
    test("AI identical copies counted once",reviewOfflineRecords(listOf(a,a)){it.id}.records==listOf(a))
    test("AI ambiguous kit excluded",reviewOfflineRecords(listOf(k,k.copy(name="different"))){it.id}.records.isEmpty())
    println("DALVETER cycle 033: $count scenarios passed")
}
