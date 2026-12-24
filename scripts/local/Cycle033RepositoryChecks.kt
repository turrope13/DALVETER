package cycle033repository

import android.net.Uri
import kotlinx.coroutines.runBlocking
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.gear.*
import java.io.File

private class MemoryStorage(var snapshot: GearSnapshot = GearSnapshot()) : GearStorage {
    var writes = 0
    var unreadable = false
    var beforeUpdate: (() -> Unit)? = null
    override fun load(): GearLoadResult = if (unreadable) GearLoadResult.Failure("read unavailable") else GearLoadResult.Success(snapshot)
    override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
        if (unreadable) return GearUpdateResult.Rejected("read unavailable")
        beforeUpdate?.also { beforeUpdate = null }?.invoke()
        return try { val next = transform(snapshot); snapshot = next; writes++; GearUpdateResult.Updated(next) }
        catch (e: Exception) { GearUpdateResult.Rejected(e.message ?: "error") }
    }
}
private object NoPhotos : GearPhotoStorage {
    override suspend fun copyFrom(uri: Uri): String = error("Photos deliberately not available in this host test")
    override fun delete(fileName: String): Boolean = error("Unexpected photo deletion")
    override fun file(fileName: String): File = error("Unexpected photo read")
    override fun totalBytes(): Long = 0
}
private fun draft(id: String?=null, name: String="Компас")=GearDraft(id,name,GearCategory.TOOLS,GearDirection.UNIVERSAL,null,"","",null,GearCondition.GOOD,null,1,"","")
fun main() = runBlocking {
    var checks=0
    fun test(label:String, ok:Boolean) { check(ok){label}; checks++; println("PASS $label") }
    val s=MemoryStorage(); val repo=GearRepository(s,NoPhotos)
    val a=repo.saveItem(draft(),emptySet()).getOrThrow().item
    val k=repo.saveKit(GearKitDraft(null,"Комплект",setOf(a.id))).getOrThrow()
    test("actual repository created item and kit",s.snapshot.items==listOf(a) && s.snapshot.kits.last()==k || s.snapshot.kits.first()==k && s.snapshot.items==listOf(a))
    val edited=repo.saveKit(GearKitDraft(k.id,"Новый комплект",setOf(a.id),k.editorToken())).getOrThrow()
    test("current token accepts edit",edited.name=="Новый комплект")
    val writes=s.writes; val snapshot=s.snapshot
    test("stale token rejects actual repository save",repo.saveKit(GearKitDraft(k.id,"Устаревший",emptySet(),k.editorToken())).isFailure)
    test("stale kit save does not write",s.writes==writes && s.snapshot==snapshot)
    test("stale kit delete rejected",repo.deleteKit(k.id,k).isFailure && s.snapshot==snapshot)
    test("new kit with old token rejected",repo.saveKit(GearKitDraft(null,"Не новый",emptySet(),k.editorToken())).isFailure)
    test("item delete rejects changed membership",repo.deleteItem(a.id,a,listOf(k)).isFailure && s.snapshot==snapshot)
    val changed=repo.saveItem(draft(a.id,"Компас 2"),setOf(k.id)).getOrThrow().item
    test("stale item delete rejected",repo.deleteItem(a.id,a,listOf(edited)).isFailure && s.snapshot.items.single()==changed)
    s.beforeUpdate={ s.snapshot=s.snapshot.copy(kits=s.snapshot.kits.map { if(it.id==edited.id)it.copy(name="Изменён между чтением и записью") else it }) }
    test("concurrent membership change rejects delete",repo.deleteItem(changed.id,changed,listOf(edited)).isFailure && s.snapshot.items.single()==changed)
    val actual=s.snapshot.kits.single { it.id==k.id }
    s.beforeUpdate={ s.snapshot=s.snapshot.copy(kits=s.snapshot.kits.map { if(it.id==actual.id)it.copy(name="Изменён ещё раз") else it }) }
    test("concurrent kit edit rejected",repo.saveKit(GearKitDraft(actual.id,"Не перезаписывать",emptySet(),actual.editorToken())).isFailure)
    val updated=s.snapshot.kits.single { it.id==k.id }
    s.unreadable=true
    test("unavailable snapshot rejects delete",repo.deleteItem(changed.id,changed,listOf(updated)).isFailure)
    s.unreadable=false
    val lease=LocalRestoreWriteBarrier.instance.tryExclusive()!!
    try { test("restore barrier blocks edit",repo.saveKit(GearKitDraft(updated.id,"Запрещено",emptySet(),updated.editorToken())).isFailure) } finally { lease.close() }
    test("valid deletion succeeds",repo.deleteItem(changed.id,changed,listOf(updated)).isSuccess && s.snapshot.items.isEmpty() && s.snapshot.kits.single { it.id==updated.id }.itemIds.isEmpty())
    val nowEmpty=s.snapshot.kits.single { it.id==updated.id }
    test("deleted item cannot be restored by stale kit draft",repo.saveKit(GearKitDraft(nowEmpty.id,"Старый",setOf(changed.id),nowEmpty.editorToken())).isFailure)
    test("valid kit deletion succeeds",repo.deleteKit(nowEmpty.id,nowEmpty).isSuccess && s.snapshot.kits.none{it.id==nowEmpty.id})
    test("built-in kit remains protected",repo.deleteKit("builtin:hike",s.snapshot.kits.single{it.id=="builtin:hike"}).isFailure)
    val stockStorage = MemoryStorage()
    val stockRepository = GearRepository(stockStorage, NoPhotos)
    val stocked = stockRepository.saveItem(draft(), emptySet()).getOrThrow().item
    val stockKit = stockRepository.saveKit(GearKitDraft(null, "Запас", setOf(stocked.id))).getOrThrow()
    val soldOut = stockRepository.saveItem(draft(stocked.id).copy(quantity = 0), setOf(stockKit.id))
    test("zero stock preserves item and kit membership",
        soldOut.isSuccess && stockStorage.snapshot.items.single().let { it.id == stocked.id && it.quantity == 0 } &&
            stockStorage.snapshot.kits.single { it.id == stockKit.id }.itemIds == listOf(stocked.id))
    val soldOutSnapshot = stockStorage.snapshot
    val soldOutWrites = stockStorage.writes
    test("negative stock rejects without rewriting inventory",
        stockRepository.saveItem(draft(stocked.id).copy(quantity = -1), setOf(stockKit.id)).isFailure &&
            stockStorage.snapshot == soldOutSnapshot && stockStorage.writes == soldOutWrites)
    println("DALVETER repository host: $checks scenarios passed")
}
