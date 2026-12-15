import ru.dikora.app.data.journal.*
import java.time.*
import kotlin.random.Random

fun main() {
    var passed = 0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val zone = ZoneId.of("Europe/Moscow")
    val a = OutingEntity(id="a", title="Личное название", kind=OutingKind.FISHING, startedAt=0L, status=OutingStatus.COMPLETED)
    val b = a.copy(id="b", startedAt=31536000000L)
    val e = JournalEventEntity(id="e", outingId="a", type=JournalEventType.FISHING_RESULT,title="Личный улов",fishCount=3, fishSpecies="Ёрш")
    fun stats(vararg es: JournalEventEntity, outings: List<OutingEntity> = listOf(a)) = calculateJournalStatistics(outings, es.toList(), zone)
    fun review(vararg es: JournalEventEntity) = calculateYearReview(1970,listOf(a,b),es.toList(),zone)
    test("no recorded count is null") { check(stats().recordedFishCountOrNull==null && stats().catchPartial) }
    test("zero is recorded when explicit") { val r=stats(e.copy(fishCount=0));check(r.recordedFishCountOrNull==0L && !r.catchPartial && r.validFishingCountEntries==1) }
    test("negative not recorded") { check(stats(e.copy(fishCount=-1)).recordedFishCountOrNull==null) }
    test("missing count not recorded") { check(stats(e.copy(fishCount=null)).fishingOutingsWithoutKnownCount==1) }
    test("positive sum") { check(stats(e).recordedFishCountOrNull==3L && !stats(e).catchPartial) }
    test("partial sum when missing another entry") { val r=stats(e,e.copy(id="e2",fishCount=null));check(r.recordedFishCountOrNull==3L && r.catchPartial && r.fishingResultsWithoutValidCount==1) }
    test("unknown other fishing outing means partial") { val r=stats(e,outings=listOf(a,b));check(r.recordedFishCountOrNull==3L && r.fishingOutingsWithoutKnownCount==1) }
    test("non-fishing without results does not make count partial") { check(!stats(e,outings=listOf(a,b.copy(kind=OutingKind.REST))).catchPartial) }
    test("wrong type count excluded") { val r=stats(e,outings=listOf(a.copy(kind=OutingKind.HUNTING)));check(r.recordedFishCountOrNull==null && r.excludedFishingResults==1 && r.catchPartial) }
    test("event conflict with another year") { val r=review(e,e.copy(outingId="b")).statistics;check(r.recordedFishCountOrNull==null && r.ambiguousFishingResultIds==1 && r.catchPartial) }
    test("irrelevant conflict not disclosed") { val r=stats(e,e.copy(id="other",outingId="b"),e.copy(id="other",outingId="b",fishCount=9));check(r.ambiguousFishingResultIds==0 && !r.catchPartial) }
    test("blank event ID counted as ambiguity") { check(stats(e.copy(id="")).ambiguousFishingResultIds==1) }
    test("identical event collapse") { check(stats(e,e).validFishingCountEntries==1) }
    test("large counts use Long") { val x=e.copy(fishCount=Int.MAX_VALUE);check(stats(x,x.copy(id="e2")).recordedFishCountOrNull==4294967294L) }
    test("annual report unknown does not emit zero") { val r=formatYearReviewReport(review(),true);check(r.contains("Количество улова неизвестно")&&!r.contains("Записанный улов:")) }
    test("annual report zero preserved") { check(formatYearReviewReport(review(e.copy(fishCount=0)),true).contains("Записанный улов: 0")) }
    test("annual CSV unknown numeric omitted") { val r=formatYearReviewCsv(review(),true);check(r.contains("catch_count_known,,0")&&!r.contains("recorded_fish_count")) }
    test("annual CSV explicit zero") { val r=formatYearReviewCsv(review(e.copy(fishCount=0)),true);check(r.contains("catch_count_known,,1")&&r.contains("recorded_fish_count,,0")) }
    test("annual report partial disclosed") { check(formatYearReviewReport(review(e,e.copy(id="e2",fishCount=null)),true).contains("Данные улова неполные")) }
    test("annual report unavailable does not reveal metrics") { val r=formatYearReviewCsv(review(e),false);check(r.contains("catch_data_available,,0")&&!r.contains("recorded_fish_count")&&!r.contains("catch_partial")) }
    test("annual report aggregate only") { val r=formatYearReviewReport(review(e),true)+formatYearReviewCsv(review(e),true);check(!r.contains("Личное")&&!r.contains("Личный")&&!r.contains("Ёрш")) }
    test("month boundary uses zone") { val time=Instant.parse("2025-12-31T22:00:00Z").toEpochMilli();val r=calculateYearReview(2026,listOf(a.copy(startedAt=time)),listOf(e),zone);check(r.monthlyCounts.first()==1 && r.statistics.recordedFishCountOrNull==3L) }
    test("large history count coverage") { val rows=(1..10000).map{e.copy(id="$it",fishCount=if(it%2==0)1 else null)};val r=calculateJournalStatistics(listOf(a),rows,zone);check(r.recordedFishCountOrNull==5000L && r.validFishingCountEntries==5000 && r.catchPartial) }
    test("random count coverage") { val rng=Random(42);repeat(200){val counts=List(40){rng.nextInt(-2,6)};val r=stats(*counts.mapIndexed{i,n->e.copy(id="$i",fishCount=n)}.toTypedArray());val valid=counts.filter{it>=0};check(r.recordedFishCountOrNull==valid.takeIf{it.isNotEmpty()}?.sumOf{it.toLong()}&&r.validFishingCountEntries==valid.size)} }
    test("species unknown count is not explicit zero") { val x=stats(e.copy(fishCount=null)).species.single();check(x.recordedCountOrNull==null && x.uncountedResultEntries==1) }
    test("species explicit zero remains known") { val x=stats(e.copy(fishCount=0)).species.single();check(x.recordedCountOrNull==0L && x.validCountEntries==1) }
    test("species partial counts stay separate") { val x=stats(e,e.copy(id="other",fishCount=-1)).species.single();check(x.recordedCountOrNull==3L && x.resultEntries==2 && x.uncountedResultEntries==1) }
    test("species spelling stable under reordering") { val x=e.copy(id="other",fishSpecies="ерш");check(stats(e,x).species==stats(x,e).species) }
    test("species Unicode equivalent merged") { val x=e.copy(id="other",fishSpecies="Е\u0308рш");check(stats(e,x).species.single().recordedCountOrNull==6L) }
    test("blank species excluded") { check(stats(e.copy(fishSpecies="   ")).species.isEmpty()) }
    val hunt=a.copy(kind=OutingKind.HUNTING)
    val h=e.copy(type=JournalEventType.HUNT_OBSERVATION,huntOutcome=HuntOutcome.OBSERVATION)
    test("hunt observations and harvest counted as events") { val x=calculateHuntingJournalSummary(listOf(hunt),listOf(h,h.copy(id="h2",huntOutcome=HuntOutcome.HARVEST)));check(x==HuntingJournalSummary(1,1,0,0,0)) }
    test("hunt missing outcome is explicit") { val x=calculateHuntingJournalSummary(listOf(hunt),listOf(h.copy(huntOutcome=null)));check(x.totalEvents==1 && x.unknownOutcome==1) }
    test("hunt wrong outing excluded") { check(calculateHuntingJournalSummary(listOf(a),listOf(h))==HuntingJournalSummary(0,0,0,1,0)) }
    test("hunt conflicting ID outside selected outing excluded") { check(calculateHuntingJournalSummary(listOf(hunt),listOf(h,h.copy(outingId="outside")))==HuntingJournalSummary(0,0,0,0,1)) }
    test("hunt identical duplicate collapses") { check(calculateHuntingJournalSummary(listOf(hunt),listOf(h,h)).observations==1) }
    test("hunt blank ID excluded") { check(calculateHuntingJournalSummary(listOf(hunt),listOf(h.copy(id=""))).ambiguousEventIds==1) }
    println("CYCLE 042: $passed scenarios passed")
}
