import ru.dikora.app.data.journal.*
import ru.dikora.app.data.core.LocalTextQuery
import java.time.*
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val zone = ZoneId.of("Europe/Moscow")
    val a = OutingEntity(id="a", title="Ёлка", note="Щука", kind=OutingKind.FISHING, startedAt=0, status=OutingStatus.COMPLETED)
    val b = a.copy(id="b", title="Озеро", note="Окунь", startedAt=86400000)
    val e = JournalEventEntity(id="event", outingId="a", type=JournalEventType.FISHING_RESULT,title="Улов",fishCount=3)
    test("identical event collapsed") { check(selectJournalEvents(listOf(e,e),setOf("a")).events==listOf(e)) }
    test("conflict within outing") { val x=selectJournalEvents(listOf(e,e.copy(fishCount=4)),setOf("a"));check(x.events.isEmpty() && x.affectedOutingIds==setOf("a")) }
    test("conflict outside selected period") { val x=selectJournalEvents(listOf(e,e.copy(outingId="b")),setOf("a"));check(x.events.isEmpty() && x.ambiguousIds==setOf("event")) }
    test("outside selected scope order independent") { check(selectJournalEvents(listOf(e.copy(outingId="b"),e),setOf("a")).affectedOutingIds==setOf("a")) }
    test("conflict with orphan row") { check(selectJournalEvents(listOf(e,e.copy(outingId="gone")),setOf("a")).events.isEmpty()) }
    test("third conflicting row") { val x=selectJournalEvents(listOf(e,e.copy(outingId="b"),e.copy(outingId="c")),setOf("c"));check(x.affectedOutingIds==setOf("c") && x.events.isEmpty()) }
    test("unrelated conflict not disclosed") { val x=selectJournalEvents(listOf(e,e.copy(fishCount=9)),setOf("b"));check(x.ambiguousIds.isEmpty() && x.affectedOutingIds.isEmpty()) }
    test("blank event excluded") { check(selectJournalEvents(listOf(e.copy(id="")),setOf("a")).affectedOutingIds==setOf("a")) }
    test("cross-type conflict") { check(selectJournalEvents(listOf(e,e.copy(type=JournalEventType.NOTE)),setOf("a")).events.isEmpty()) }
    test("zero catch remains unknown after conflict") { val x=calculateFishingAnalytics(listOf(a),listOf(e.copy(fishCount=0),e.copy(outingId="b")));check(x.outingsWithExplicitZeroCatch==0 && x.outingsWithUnknownResult==1) }
    test("statistics reject external conflicting catch") { check(calculateJournalStatistics(listOf(a),listOf(e,e.copy(outingId="b")),zone).recordedFishCount==0L) }
    test("year review rejects external conflicting catch") { check(calculateYearReview(1970,listOf(a,b),listOf(e,e.copy(outingId="other")),zone).statistics.recordedFishCount==0L) }
    val idx=JournalHistoryIndex(listOf(a,b,a),zone,mapOf("a" to "Северное озеро"))
    test("normalized cross fields") { check(idx.filter(null,"елка щука",null)==listOf(a)) }
    test("linked place search") { check(idx.filter(null,"озеро щука",null)==listOf(a)) }
    test("blank search") { check(idx.filter(null,"",null)==listOf(a,b)) }
    test("favorites applied before result") { check(idx.filter(null,"озеро",null,setOf("b"))==listOf(b)) }
    test("empty favorites") { check(idx.filter(null,"",null,emptySet()).isEmpty()) }
    test("invalid query") { check(idx.filter(null,"!?",null).isEmpty()) }
    test("overlong query") { check(idx.filter(null,"а".repeat(257),null).isEmpty()) }
    test("local calendar boundaries") { val date=LocalDate.of(1970,1,1);check(idx.filter(null,"",InclusiveJournalDateRange(date,date))==listOf(a)) }
    test("kind filter") { check(idx.filter(OutingKind.HUNTING,"",null).isEmpty()) }
    test("conflicting identity before query") { val x=JournalHistoryIndex(listOf(a,a.copy(note="другое"),b),zone);check(x.excludedIdentities==1 && x.filter(null,"щука",null).isEmpty()) }
    test("blank identity") { val x=JournalHistoryIndex(listOf(a.copy(id=" ")),zone);check(x.excludedIdentities==1 && x.filter(null,"",null).isEmpty()) }
    test("prepared fields match direct query") { check(LocalTextQuery("ёлка щука").matchesNormalized(sequenceOf(LocalTextQuery.normalize("Ёлка"),"щука"))) }
    test("invalid raw query avoids building journal index") {
        val unreadable=object:AbstractList<OutingEntity>() { override val size=10000;override fun get(index:Int):OutingEntity=error("Must not read") }
        check(filterJournalOutings(unreadable,null,"?",null,zone).isEmpty())
    }
    test("inverted dates avoid building journal index") {
        val unreadable=object:AbstractList<OutingEntity>() { override val size=10000;override fun get(index:Int):OutingEntity=error("Must not read") }
        val range=InclusiveJournalDateRange(LocalDate.of(2026,1,2),LocalDate.of(2026,1,1))
        check(filterJournalOutings(unreadable,null,"",range,zone).isEmpty() && idx.filter(null,"",range).isEmpty())
    }
    test("large repeated index queries") { val rows=(0 until 10000).map { a.copy(id="$it",title=if(it%2==0) "Ёлка" else "Озеро") }; val index=JournalHistoryIndex(rows,zone); repeat(10){check(index.filter(null,"елка",null).size==5000)} }
    test("random event index agrees with reference") { val rng=Random(41);repeat(200){val rows=List(100){e.copy(id="${rng.nextInt(20)}",outingId="${rng.nextInt(4)}",fishCount=rng.nextInt(5))};val scope=setOf("1","2");val expected=rows.distinct().groupBy{it.id}.values.mapNotNull{it.singleOrNull()}.filter{it.outingId in scope};check(selectJournalEvents(rows,scope).events==expected)} }
    test("compatible domain events") { check(isJournalEventCompatible(OutingKind.FISHING,JournalEventType.FISHING_RESULT) && isJournalEventCompatible(OutingKind.HUNTING,JournalEventType.HUNT_OBSERVATION)) }
    test("incompatible domain events") { check(!isJournalEventCompatible(OutingKind.REST,JournalEventType.FISHING_RESULT) && !isJournalEventCompatible(OutingKind.FISHING,JournalEventType.HUNT_OBSERVATION)) }
    test("orphan event never compatible") { check(!isJournalEventCompatible(null,JournalEventType.NOTE)) }
    val lure = e.copy(lure="Воблер")
    test("lure unknown is not a recorded zero") { val r=calculateFishingAnalytics(listOf(a),listOf(lure.copy(fishCount=null)));check(r.lures.isEmpty() && r.luresWithoutKnownCount==1) }
    test("lure explicit zero remains known") { val r=calculateFishingAnalytics(listOf(a),listOf(lure.copy(fishCount=0)));check(r.lures.single().recordedFish==0L && r.luresWithoutKnownCount==0) }
    test("lure incomplete count separately disclosed") { val r=calculateFishingAnalytics(listOf(a),listOf(lure,lure.copy(id="missing",fishCount=null,lure=" воблер ")));check(r.lures.single().recordedFish==3L && r.lures.single().resultEntries==1 && r.lures.single().uncountedResultEntries==1) }
    test("lure invalid count not added") { val r=calculateFishingAnalytics(listOf(a),listOf(lure,lure.copy(id="negative",fishCount=-1)));check(r.lures.single().recordedFish==3L && r.lures.single().uncountedResultEntries==1) }
    test("unknown lure groups counted separately") { val r=calculateFishingAnalytics(listOf(a),listOf(lure,lure.copy(id="missing",fishCount=null,lure="Блесна")));check(r.lures.size==1 && r.luresWithoutKnownCount==1) }
    test("lure spelling stable in reversed rows") { val rows=listOf(lure,lure.copy(id="two",lure="воблер"));check(calculateFishingAnalytics(listOf(a),rows)==calculateFishingAnalytics(listOf(a),rows.reversed())) }
    test("other outing kind not counted in unknown lure totals") { val r=calculateFishingAnalytics(listOf(a.copy(kind=OutingKind.REST)),listOf(lure.copy(fishCount=null)));check(r.luresWithoutKnownCount==0) }
    println("CYCLE 041: $passed scenarios passed")
}
