package cycle045
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.core.*
import java.math.BigDecimal
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CancellationException
private class MemoryStore(var snapshot: SafetySnapshot = SafetySnapshot()): SafetyStorage {
    var fail = false; var cancel = false; var writes = 0
    @Synchronized override fun load() = SafetyLoadResult.Success(snapshot)
    @Synchronized override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
        if(cancel) throw CancellationException("cancelled")
        if(fail) return SafetyWriteResult.Failure("write unavailable")
        return try { snapshot = transform(snapshot); writes++; SafetyWriteResult.Success(snapshot) }
        catch(e: Exception) { SafetyWriteResult.Failure(e.message ?: "error") }
    }
}
fun main() {
    var count=0
    fun test(name:String, block:()->Boolean) { check(block()){name}; println("PASS $name");count++ }
    val store=MemoryStore(); val a=SafetyRepository(store);val b=SafetyRepository(store)
    val c=a.saveContact(name="Контакт",phone="123").getOrThrow()
    val c2=b.saveContact(c.id,"Друг","456",expected=c).getOrThrow()
    test("contact old editor rejected"){a.saveContact(c.id,"Старый","789",expected=c).isFailure}
    test("contact stale deletion rejected"){a.deleteContact(c.id,c).isFailure}
    test("contact current data retained"){store.snapshot.contacts.single()==c2}
    test("contact no stale writes"){store.writes==2}
    test("contact expected belongs to existing target"){a.saveContact(name="Новый",phone="123",expected=c2).isFailure}
    test("contact current delete accepted"){a.deleteContact(c2.id,c2).isSuccess&&store.snapshot.contacts.isEmpty()}
    val kind=SafetyChecklistKind.BEFORE_DEPARTURE
    fun items()=store.snapshot.checklists.single{it.kind==kind}.items
    val first=items().first();val second=items()[1]
    test("checklist current toggle accepted"){a.setChecklistChecked(kind,first.id,true,first).isSuccess}
    test("stale checkbox rejected"){b.setChecklistChecked(kind,first.id,false,first).isFailure}
    test("stale text editor rejected"){b.updateChecklistItem(kind,first.id,"Устаревший текст",first).isFailure}
    test("stale checklist delete rejected"){b.deleteChecklistItem(kind,first.id,first).isFailure}
    test("independent item still editable"){a.updateChecklistItem(kind,second.id,"Новая проверка",second).isSuccess}
    test("independent edit retains first item"){items().first().checked}
    val baseline=store.snapshot.checklists
    val custom=b.addChecklistItem(kind,"Дополнительная проверка").getOrThrow()
    test("stale reset rejected"){a.restoreDefaultChecklists(baseline).isFailure}
    test("stale reset retains custom item"){custom in items()}
    test("stale reset retains other edits"){items().first().checked && items()[1].title=="Новая проверка"}
    test("current reset succeeds"){a.restoreDefaultChecklists(store.snapshot.checklists).isSuccess&&store.snapshot.checklists==defaultSafetyChecklists()}
    val race=items().first();val gate=CountDownLatch(1);val wins=AtomicInteger(0)
    val threads=(1..2).map{n->Thread{gate.await();if((if(n==1)a else b).updateChecklistItem(kind,race.id,"Правка $n",race).isSuccess)wins.incrementAndGet()}.apply{start()}}
    gate.countDown();threads.forEach{it.join()}
    test("parallel edits exactly one succeeds"){wins.get()==1}
    val beforeFailure=store.snapshot;store.fail=true
    test("storage failure propagated"){a.setChecklistChecked(kind,race.id,true,items().first()).isFailure}
    test("storage failure preserves snapshot"){store.snapshot==beforeFailure};store.fail=false
    store.cancel=true
    test("cancellation propagated"){try{a.restoreDefaultChecklists();false}catch(e:CancellationException){true}};store.cancel=false
    store.snapshot=store.snapshot.copy(checklists=store.snapshot.checklists.map{if(it.kind==kind)it.copy(items=it.items+it.items.first())else it})
    test("duplicate checklist ID rejected"){a.deleteChecklistItem(kind,race.id).isFailure}
    val dup=SafetyContact(id="duplicate",name="A",phone="123")
    store.snapshot=SafetySnapshot(contacts=listOf(dup,dup.copy(name="B")))
    test("duplicate contact edit rejected"){a.saveContact(dup.id,"C","321",expected=dup).isFailure}
    test("duplicate contact delete rejected"){a.deleteContact(dup.id,dup).isFailure}
    val travel=estimateFieldTravel(BigDecimal("2.5"),BigDecimal("5"),10)!!
    test("travel total includes breaks"){travel.totalMinutes==40L}
    test("return reserve included"){compareFieldReturnBudget(travel,60,15)==FieldReturnBudget(55,5,0)}
    test("return shortfall"){compareFieldReturnBudget(travel,30,15)==FieldReturnBudget(55,0,25)}
    test("exact time balance"){compareFieldReturnBudget(travel,55,15)==FieldReturnBudget(55,0,0)}
    test("zero available legitimate"){compareFieldReturnBudget(travel,0,0)==FieldReturnBudget(40,0,40)}
    test("unknown available not zero"){compareFieldReturnBudget(travel,null,0)==null}
    test("unknown travel not zero"){compareFieldReturnBudget(null,10,0)==null}
    test("negative reserve invalid"){compareFieldReturnBudget(travel,60,-1)==null}
    test("reserve upper limit"){compareFieldReturnBudget(travel,60,10081)==null}
    test("available upper limit"){compareFieldReturnBudget(travel,525601,0)==null}
    test("negative available invalid"){compareFieldReturnBudget(travel,-1,0)==null}
    test("inconsistent travel invalid"){compareFieldReturnBudget(FieldTravelEstimate(20,19),50,0)==null}
    test("negative travel invalid"){compareFieldReturnBudget(FieldTravelEstimate(-1,1),50,0)==null}
    test("long overflow rejected"){compareFieldReturnBudget(FieldTravelEstimate(0,Long.MAX_VALUE),0,1)==null}
    test("maximum exact shortfall retained"){compareFieldReturnBudget(FieldTravelEstimate(0,Long.MAX_VALUE),0,0)?.shortfallMinutes==Long.MAX_VALUE}
    test("zero duration and zero available"){compareFieldReturnBudget(FieldTravelEstimate(0,0),0,0)==FieldReturnBudget(0,0,0)}
    val random=java.util.Random(45)
    test("1000 bounded budget comparisons"){(1..1000).all{val m=random.nextInt(525601);val avail=random.nextInt(525601);val res=random.nextInt(10081);val out=compareFieldReturnBudget(FieldTravelEstimate(m.toLong(),m.toLong()),avail,res)!!;out.requiredMinutes==m.toLong()+res && out.spareMinutes-out.shortfallMinutes==avail.toLong()-m-res && (out.spareMinutes==0L||out.shortfallMinutes==0L)}}
    println("$count scenarios passed")
}
