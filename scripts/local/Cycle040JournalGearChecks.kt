package ru.dikora.app.data.journal

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.gear.*

private class MemoryHistory : JournalGearStorage {
    var records: Map<String, JournalGearSelection> = emptyMap()
    var writes = 0
    var unreadable = false
    var failWrite = false
    var beforeUpdate: (() -> Unit)? = null
    override fun load() = if (unreadable) JournalGearListResult.Failure("read unavailable") else JournalGearListResult.Success(records)
    override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult {
        if (unreadable) return JournalGearUpdateResult.Rejected("read unavailable")
        beforeUpdate?.also { beforeUpdate = null }?.invoke()
        return try {
            val next = transform(records)
            if (failWrite) JournalGearUpdateResult.WriteFailed("write unavailable")
            else { records = next; writes++; JournalGearUpdateResult.Updated(next) }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { JournalGearUpdateResult.Rejected(e.message ?: "rejected") }
    }
}
private fun gear(id: String, name: String) = GearItem(id,name,GearCategory.TOOLS,GearDirection.UNIVERSAL,null,null,null,null,GearCondition.GOOD,null,1,"","",1L,1L)
fun main() = runBlocking {
    var count=0
    fun test(label:String, ok:Boolean) { check(ok){label}; count++; println("PASS $label") }
    val a=gear("a","Компас"); val b=gear("b","Фонарь"); val kit=GearKit("k","Поход",listOf("a","b"),false)
    val catalog=GearSnapshot(listOf(a,b),listOf(kit)); val storage=MemoryHistory(); val repo=JournalGearRepository(storage); val other=JournalGearRepository(storage)
    val empty=JournalGearExpectation(null)
    val initial=repo.saveSelection("one",setOf("a"),"k",catalog,empty).getOrThrow()!!
    test("first selection saves item and kit snapshots",initial.items.single().name==a.name && initial.kit?.items?.size==2)
    test("load exact outing",(repo.load("one") as JournalGearListResult.Success).records==mapOf("one" to initial))
    test("load absent outing",(repo.load("absent") as JournalGearListResult.Success).records.isEmpty())
    val before=storage.records; val writes=storage.writes
    test("confirmed empty expectation cannot overwrite",repo.saveSelection("one",emptySet(),null,catalog,empty).isFailure)
    test("stale edit preserves data",storage.records==before && storage.writes==writes)
    val changed=other.saveSelection("one",setOf("a","b"),"k",catalog,JournalGearExpectation(initial)).getOrThrow()!!
    test("valid edit accepts added item",changed.items.size==2)
    test("stale removal rejected",repo.saveSelection("one",emptySet(),null,catalog,JournalGearExpectation(initial)).isFailure)
    val renamed=catalog.copy(items=listOf(a.copy(name="Новый компас"),b),kits=listOf(kit.copy(name="Новый комплект",itemIds=listOf("b"))))
    test("original labels and kit members preserved",repo.saveSelection("one",setOf("a","b"),"k",renamed,JournalGearExpectation(changed)).getOrThrow()==changed)
    test("historical snapshot survives removed inventory",repo.saveSelection("one",setOf("a","b"),"k",GearSnapshot(emptyList(),emptyList()),JournalGearExpectation(changed)).getOrThrow()==changed)
    val otherSelection=repo.saveSelection("two",setOf("b"),null,catalog,empty).getOrThrow()!!
    test("unrelated outing unaffected",storage.records["one"]==changed && storage.records["two"]==otherSelection)
    test("missing selected item fails",repo.saveSelection("three",setOf("missing"),null,catalog,empty).isFailure)
    test("missing selected kit fails",repo.saveSelection("three",emptySet(),"missing",catalog,empty).isFailure)
    test("duplicate catalog ID rejected",repo.saveSelection("three",setOf("a"),null,catalog.copy(items=listOf(a,a)),empty).isFailure)
    test("duplicate kit member rejected",repo.saveSelection("three",emptySet(),"k",catalog.copy(kits=listOf(kit.copy(itemIds=listOf("a","a")))),empty).isFailure)
    test("missing kit member rejected",repo.saveSelection("three",emptySet(),"k",catalog.copy(kits=listOf(kit.copy(itemIds=listOf("missing")))),empty).isFailure)
    test("blank item label rejected",repo.saveSelection("three",setOf("a"),null,catalog.copy(items=listOf(a.copy(name=" "))),empty).isFailure)
    test("blank optional brand rejected",repo.saveSelection("three",setOf("a"),null,catalog.copy(items=listOf(a.copy(brand=" "))),empty).isFailure)
    test("invalid outing ID rejected",repo.saveSelection("",setOf("a"),null,catalog,empty).isFailure)
    storage.beforeUpdate={storage.records=storage.records+("three" to otherSelection.copy(outingId="three"))}
    test("change immediately before mutation rejected",repo.saveSelection("three",setOf("a"),null,catalog,empty).isFailure)
    val results=listOf(async{repo.saveSelection("four",setOf("a"),null,catalog,empty)},async{other.saveSelection("four",setOf("b"),null,catalog,empty)}).map{it.await()}
    test("same baseline concurrent writers only one wins",results.count{it.isSuccess}==1)
    storage.unreadable=true
    test("unreadable storage refuses changes",repo.saveSelection("five",setOf("a"),null,catalog,empty).isFailure)
    storage.unreadable=false;storage.failWrite=true
    test("write failure not successful",repo.saveSelection("five",setOf("a"),null,catalog,empty).isFailure && "five" !in storage.records)
    storage.failWrite=false
    val lease=LocalRestoreWriteBarrier.instance.tryExclusive()!!
    try { test("restore lease blocks save and removal",repo.saveSelection("five",setOf("a"),null,catalog,empty).isFailure && repo.removeOuting("one").isFailure) } finally {lease.close()}
    storage.beforeUpdate={throw CancellationException("host cancel")}
    var cancelled=false;try {repo.saveSelection("five",setOf("a"),null,catalog,empty)}catch(e:CancellationException){cancelled=true}
    test("cancellation propagated",cancelled)
    test("writer admission released on cancellation",LocalRestoreWriteBarrier.instance.tryExclusive()?.use{true}==true)
    test("valid clearing keeps other histories",repo.saveSelection("one",emptySet(),null,catalog,JournalGearExpectation(changed)).getOrThrow()==null && storage.records["two"]==otherSelection)
    test("explicit cleanup only selected outing",repo.removeOuting("two").isSuccess && "two" !in storage.records && "three" in storage.records)
    test("blank catalog ID rejected",repo.saveSelection("five",setOf("a"),null,catalog.copy(items=listOf(a,a.copy(id=" "))),empty).isFailure)
    test("blank kit ID rejected",repo.saveSelection("five",emptySet()," ",catalog,empty).isFailure)
    val recent=initial.copy(outingId="recent",items=listOf(initial.items.single().copy(name="Новый компас")),kit=null)
    val history=mapOf("one" to initial,"recent" to recent,"orphan" to initial.copy(outingId="orphan"))
    val dates=mapOf("one" to 1L,"recent" to 2L)
    val summary=summarizeJournalGearUsage(history,dates)
    test("stable ID groups renamed historical item",summary.items.first()==JournalGearUsage("a","Новый компас",2))
    test("kit and selected item count only once per outing",summary.items.first().outingCount==2)
    test("orphan excluded from kit total",summary.kits.single().outingCount==1)
    test("old item remains in history",summary.items.single{it.id=="b"}.name=="Фонарь")
    test("empty confirmed history empty totals",summarizeJournalGearUsage(history,emptyMap()).items.isEmpty())
    test("zero limit produces empty lists",summarizeJournalGearUsage(history,dates,0).items.isEmpty())
    test("mismatched map key excluded",summarizeJournalGearUsage(mapOf("wrong" to initial),mapOf("wrong" to 1L)).items.isEmpty())
    test("tie labels deterministic",summarizeJournalGearUsage(history,dates.mapValues{1L}).items.first().name=="Компас")
    val many=(1..10000).associate { n -> "$n" to initial.copy(outingId="$n") }
    test("10000 linked snapshots count once per outing",summarizeJournalGearUsage(many,many.keys.associateWith{1L}).items.all{it.outingCount==10000})
    println("DALVETER JournalGearRepository: $count scenarios passed")
}
