package ru.dikora.app.data.planner

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import java.util.UUID
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

/** Memory implementation of the exact production contract, not a SharedPreferences test. */
private class MemoryPlanner(var plans: List<PlannerPlan> = emptyList()) : PlannerStorage {
    var writes = 0
    var unreadable = false
    var rejectWrite = false
    var beforeUpdate: (() -> Unit)? = null
    override fun load() = if (unreadable) PlannerLoadResult.Failure("read unavailable") else PlannerLoadResult.Success(plans)
    override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
        if (unreadable) return PlannerUpdateResult.Rejected("read unavailable")
        beforeUpdate?.also { beforeUpdate = null }?.invoke()
        return try {
            val next = transform(plans)
            if (rejectWrite) PlannerUpdateResult.WriteFailed("write unavailable")
            else { plans = next; writes++; PlannerUpdateResult.Updated(next) }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { PlannerUpdateResult.Rejected(e.message ?: "error") }
    }
}
private fun draft(title: String = "Выезд") = PlannerPlanDraft(title=title,type=PlannerTripType.REST,startsAt=1000,durationMinutes=60,placeId=null,notes="",goals="",status=PlannerStatus.DRAFT,gearKitIds=emptySet())
fun main() = runBlocking {
    var count=0
    fun test(label:String, ok:Boolean) { check(ok){label}; count++; println("PASS $label") }
    val storage=MemoryPlanner(); val repo=PlannerRepository(storage); val other=PlannerRepository(storage)
    val token=UUID.randomUUID(); val p=repo.save(draft(),token).getOrThrow()
    test("creation uses requested ID",p.id==token.toString() && storage.plans.single()==p)
    test("creation retry is idempotent",repo.save(draft(),token).getOrThrow()==p && storage.plans.size==1)
    val unchanged = draft("  Выезд  ").copy(id=p.id, expectedUpdatedAt=p.updatedAt)
    test("unchanged plan editor keeps the reviewed revision",repo.save(unchanged).getOrThrow()==p)
    val revised = other.save(unchanged.copy(notes="Новые данные")).getOrThrow()
    test("real edit using the reviewed revision succeeds",revised.notes=="Новые данные" && revised.updatedAt>p.updatedAt)
    test("unchanged payload cannot bypass a stale revision check",repo.save(unchanged).isFailure && storage.plans.single()==revised)

    test("blank title fails",repo.save(draft(" ")).isFailure)
    test("invalid duration fails",repo.save(draft().copy(durationMinutes=0)).isFailure)
    test("overflow date fails",repo.save(draft().copy(startsAt=Long.MAX_VALUE)).isFailure)
    val q=repo.save(draft("Другая поездка")).getOrThrow()
    val a=repo.addChecklistEntry(p.id,"Компас",PlannerChecklistKind.TASK).getOrThrow().checklist.single()
    val b=repo.addChecklistEntry(p.id,"Вода",PlannerChecklistKind.REQUIRED_ITEM).getOrThrow().checklist.last()
    test("unique entries created",a.id!=b.id)
    val changed=other.setChecklistCompleted(p.id,a.id,true,a).getOrThrow().checklist.first()
    test("current completion succeeds",changed.isCompleted)
    val before=storage.plans; val writes=storage.writes
    test("stale rename rejected",repo.renameChecklistEntry(p.id,a.id,"Старое",a).isFailure)
    test("stale toggle rejected",repo.setChecklistCompleted(p.id,a.id,false,a).isFailure)
    test("stale delete rejected",repo.deleteChecklistEntry(p.id,a.id,a).isFailure)
    test("stale full update rejected",repo.updateChecklistEntry(p.id,a.id,"Старое",false,a).isFailure)
    test("conflicts do not write",storage.plans==before && storage.writes==writes)
    val b2=repo.renameChecklistEntry(p.id,b.id,"Запас воды",b).getOrThrow().checklist.last()
    test("independent entry edit preserved",b2.title=="Запас воды" && storage.plans.single{it.id==p.id}.checklist.first()==changed)
    test("entry owner cannot be substituted",repo.deleteChecklistEntry(q.id,b2.id,b2).isFailure)
    test("expected ID mismatch rejected",repo.renameChecklistEntry(p.id,b2.id,"Неверно",changed).isFailure)
    storage.beforeUpdate={ storage.plans=storage.plans.map{ if(it.id==p.id)it.copy(checklist=it.checklist.map{entry->if(entry.id==b2.id)entry.copy(isCompleted=true) else entry}) else it } }
    test("change immediately before mutation rejected",repo.deleteChecklistEntry(p.id,b2.id,b2).isFailure)
    val latest=storage.plans.single{it.id==p.id}.checklist.last()
    test("actual updated entry remains",latest.isCompleted)
    test("confirmed entry delete succeeds",repo.deleteChecklistEntry(p.id,latest.id,latest).getOrThrow().checklist==listOf(changed))
    val status=repo.setStatus(p.id,PlannerStatus.PLANNED,PlannerStatus.DRAFT).getOrThrow()
    test("current status accepted",status.status==PlannerStatus.PLANNED)
    test("stale status rejected",other.setStatus(p.id,PlannerStatus.CANCELLED,PlannerStatus.DRAFT).isFailure)
    val results=listOf(async{repo.setStatus(p.id,PlannerStatus.PREPARING,PlannerStatus.PLANNED)},async{other.setStatus(p.id,PlannerStatus.IN_PROGRESS,PlannerStatus.PLANNED)}).map{it.await()}
    test("concurrent same baseline only one wins",results.count{it.isSuccess}==1)
    val stale=status
    test("stale plan delete rejected",repo.deletePlan(p.id,stale).isFailure)
    val recent=storage.plans.single{it.id==p.id}
    test("stale form rejected",repo.save(draft().copy(id=p.id,expectedUpdatedAt=p.updatedAt)).isFailure)
    val withLink=repo.linkOuting(p.id,"outing-1").getOrThrow()
    test("linked outing ID added",withLink.linkedOutingIds==listOf("outing-1"))
    test("duplicate outing link idempotent",repo.linkOuting(p.id,"outing-1").getOrThrow()==withLink)
    test("stale unlink refused",repo.unlinkOuting(recent,"outing-1").isFailure)
    test("current unlink preserves plan",repo.unlinkOuting(withLink,"outing-1").getOrThrow().linkedOutingIds.isEmpty())
    storage.unreadable=true
    test("unavailable storage rejects edit",repo.setStatus(p.id,PlannerStatus.COMPLETED).isFailure)
    storage.unreadable=false; storage.rejectWrite=true
    val noWrite=storage.plans
    test("write failure not reported success",repo.setStatus(p.id,PlannerStatus.COMPLETED).isFailure && storage.plans==noWrite)
    storage.rejectWrite=false
    storage.beforeUpdate={throw CancellationException("host cancel")}
    var cancelled=false; try{repo.setStatus(p.id,PlannerStatus.COMPLETED)}catch(e:CancellationException){cancelled=true}
    test("cancellation propagated",cancelled)
    test("mutex released after cancellation",repo.setStatus(p.id,PlannerStatus.COMPLETED).isSuccess)
    val lease = LocalRestoreWriteBarrier.instance.tryExclusive()!!
    val blockedState = storage.plans
    try {
        test("restore barrier blocks all planner mutations",repo.save(draft()).isFailure && repo.setStatus(p.id,PlannerStatus.PLANNED).isFailure && repo.deletePlan(p.id).isFailure)
        test("blocked mutations preserve all plans",storage.plans==blockedState)
    } finally { lease.close() }
    test("writer admission released after exclusive lease",LocalRestoreWriteBarrier.instance.tryExclusive()?.use { true } == true)
    val good=storage.plans
    val current=good.single{it.id==p.id}
    storage.plans=good+current
    test("ambiguous owner refused",repo.setStatus(p.id,PlannerStatus.DRAFT).isFailure && repo.deletePlan(p.id).isFailure)
    storage.plans=good.map{if(it.id==p.id) it.copy(checklist=listOf(changed,changed)) else it}
    test("ambiguous entry refused",repo.deleteChecklistEntry(p.id,changed.id,changed).isFailure)
    storage.plans=good+current.copy(id="")
    test("blank owner refused",repo.setStatus("",PlannerStatus.DRAFT).isFailure)
    storage.plans=good
    test("confirmed plan delete preserves other plan",repo.deletePlan(p.id,current).isSuccess && storage.plans==listOf(q))
    test("write permitted again after restore lease",repo.setStatus(q.id,PlannerStatus.PREPARING).isSuccess)
    val duplicate = q.copy(id=token.toString())
    storage.plans = listOf(duplicate,duplicate)
    test("ambiguous creation token refused",repo.save(draft(),token).isFailure && storage.plans.size==2)
    println("DALVETER PlannerRepository: $count scenarios passed")
}
