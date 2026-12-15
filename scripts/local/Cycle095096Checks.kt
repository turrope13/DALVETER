import ru.dikora.app.data.journal.*
import ru.dikora.app.ui.theme.*
fun main() {
 var count=0
 fun test(name:String, block:()->Unit){block();count++;println("PASS $name")}
 val a=OutingEntity(id="a",kind=OutingKind.FISHING,title="A",startedAt=0)
 val b=a.copy(id="b",kind=OutingKind.HUNTING)
 val e=JournalEventEntity(id="e",outingId="a",type=JournalEventType.FISHING_RESULT,title="E")
 val p=JournalPhotoEntity(id="p",outingId="a",eventId="e",localFileName="p.jpg",mimeType="image/jpeg")
 fun inspect(o:List<OutingEntity> = listOf(a,b),ev:List<JournalEventEntity> = listOf(e),ph:List<JournalPhotoEntity> = listOf(p))=inspectJournalRows(o,ev,ph)
 test("valid"){check(inspect()==JournalRowIntegrity(0,0,0,0))}
 test("missing owner"){check(inspect(o=listOf(b))==JournalRowIntegrity(1,1,0,0))}
 test("wrong type"){check(inspect(ev=listOf(e.copy(type=JournalEventType.HUNT_OBSERVATION)))==JournalRowIntegrity(0,1,0,1))}
 test("blank outing"){check(inspect(o=listOf(a.copy(id=""),b))==JournalRowIntegrity(1,1,1,0))}
 test("duplicate outing"){check(inspect(o=listOf(a,a,b))==JournalRowIntegrity(1,1,2,0))}
 test("blank event"){check(inspect(ev=listOf(e.copy(id="")))==JournalRowIntegrity(0,1,1,0))}
 test("duplicate event"){check(inspect(ev=listOf(e,e.copy(title="other")))==JournalRowIntegrity(0,1,2,0))}
 test("duplicate photo"){check(inspect(ph=listOf(p,p))==JournalRowIntegrity(0,0,2,0))}
 test("blank photo"){check(inspect(ph=listOf(p.copy(id=" ")))==JournalRowIntegrity(0,0,1,0))}
 test("cross outing photo"){check(inspect(ph=listOf(p.copy(outingId="b"))).invalidPhotoLinks==1)}
 test("standalone photo"){check(inspect(ph=listOf(p.copy(eventId=null))).invalidPhotoLinks==0)}
 test("neutral event"){check(inspect(ev=listOf(e.copy(type=JournalEventType.NOTE))).incompatibleEvents==0)}
 test("empty"){check(inspect(emptyList(),emptyList(),emptyList())==JournalRowIntegrity(0,0,0,0))}
 test("10000 records"){check(inspect(ev=(1..10000).map{e.copy(id="e$it")},ph=emptyList())==JournalRowIntegrity(0,0,0,0))}
 println("Journal checks: $count");count=0
 test("normal"){check(!useIconOnlyDikoraNavigation(360f,1f,5))}
 test("narrow"){check(useIconOnlyDikoraNavigation(270f,1f,5))}
 test("large font narrow"){check(useIconOnlyDikoraNavigation(360f,1.5f,5))}
 test("large font wide"){check(!useIconOnlyDikoraNavigation(600f,1.5f,5))}
 test("very large font"){check(useIconOnlyDikoraNavigation(1000f,2f,5))}
 test("six destinations"){check(useIconOnlyDikoraNavigation(320f,1f,6))}
 test("four destinations"){check(!useIconOnlyDikoraNavigation(240f,1f,4))}
 test("threshold"){check(!useIconOnlyDikoraNavigation(280f,1f,5));check(useIconOnlyDikoraNavigation(279.99f,1f,5))}
 test("invalid dimensions"){check(useIconOnlyDikoraNavigation(Float.NaN,1f,5));check(useIconOnlyDikoraNavigation(Float.POSITIVE_INFINITY,1f,5));check(useIconOnlyDikoraNavigation(0f,1f,5))}
 test("invalid inputs"){check(useIconOnlyDikoraNavigation(360f,Float.NaN,5));check(useIconOnlyDikoraNavigation(360f,0f,5));check(useIconOnlyDikoraNavigation(360f,1f,0))}
 test("legacy overload"){check(useIconOnlyDikoraNavigation(360,1.5f));check(!useIconOnlyDikoraNavigation(360,1f))}
 println("Layout checks: $count")
}
