import ru.dikora.app.data.gear.*
import java.time.*
import ru.dikora.app.data.ai.*
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.core.*
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.activePlannerGearItems
private val today = LocalDate.of(2026,12,12)
private fun item(id:String,q:Int=1,c:GearCondition=GearCondition.GOOD,care:GearCare=GearCare(),cost:Double?=10.0)=GearItem(id,"Ёлочный рюкзак",GearCategory.BAGS,GearDirection.UNIVERSAL,null,"Север","М-20",null,c,cost,q,"лёгкий","дальний поход",1,1,care)
private var count=0
private fun test(n:String,b:()->Unit){ b();count++;println("PASS $n") }
fun main(){
 fun review(items:List<GearItem>,vararg ids:String)=reviewGearAttention(items,ids.toList(),today)
 test("empty"){check(review(emptyList()).isEmpty())}
 test("unknown dates"){check(review(listOf(item("a")),"a").isEmpty())}
 for(d in -1L..1L) test("expiry offset $d"){check(review(listOf(item("a",care=GearCare(expiresOn=today.plusDays(d)))),"a").isNotEmpty()==(d<=0))}
 test("service due"){check(review(listOf(item("a",care=GearCare(serviceOn=today))),"a").single().reasons==setOf(GearAttentionReason.SERVICE))}
 test("independent reasons"){check(review(listOf(item("a",0,GearCondition.REPAIR,GearCare(expiresOn=today,serviceOn=today))),"a").single().reasons==setOf(GearAttentionReason.OUT_OF_STOCK,GearAttentionReason.REPAIR,GearAttentionReason.EXPIRY,GearAttentionReason.SERVICE))}
 test("worn"){check(review(listOf(item("a",c=GearCondition.WORN)),"a").single().reasons==setOf(GearAttentionReason.WORN))}
 test("duplicate selection"){check(review(emptyList(),"a","a").size==1)}
 test("conflicting inventory"){check(review(listOf(item("a",0),item("a",1)),"a").single().reasons==setOf(GearAttentionReason.UNRESOLVED))}
 test("identical duplicates"){val a=item("a",0);check(review(listOf(a,a),"a").single().reasons==setOf(GearAttentionReason.OUT_OF_STOCK))}
 test("negative stock"){check(review(listOf(item("a",-1)),"a").single().item==null)}
 test("blank id"){check(review(listOf(item("")),"").single().item==null)}
 test("unselected ignored"){check(review(listOf(item("a",0)),"b").single().id=="b")}
 test("stable issue order"){check(review(listOf(item("a",0),item("c",c=GearCondition.REPAIR)),"c","a","b").map{it.id}==listOf("b","a","c"))}
 test("cross midnight"){check(gearTripReviewDate(Instant.parse("2026-12-12T22:30:00Z").toEpochMilli(),120,ZoneOffset.UTC)==today.plusDays(1))}
 test("zone"){check(gearTripReviewDate(Instant.parse("2026-12-12T21:00:00Z").toEpochMilli(),60,ZoneId.of("Europe/Moscow"))==today.plusDays(1))}
 test("invalid duration"){check(gearTripReviewDate(1,0,ZoneOffset.UTC)==null)}
 test("invalid start"){check(gearTripReviewDate(0,1,ZoneOffset.UTC)==null)}
 test("overflow"){check(gearTripReviewDate(Long.MAX_VALUE,1,ZoneOffset.UTC)==null)}
 test("invalid year"){check(gearTripReviewDate(Long.MAX_VALUE-100000,1,ZoneOffset.UTC)==null)}
 val kit=GearKit("k","Зимний комплект",listOf("a","a"),false)
 test("kit due status"){val h=analyzeGearInventory(GearSnapshot(listOf(item("a",care=GearCare(serviceOn=today))),listOf(kit)),today).kits.single();check(h.status==GearKitStatus.NEEDS_ATTENTION&&h.dateReviewItemIds==setOf("a")&&h.totalReferences==1&&h.knownIssueFreeReferences==0)}
 test("kit union no double count"){check(analyzeGearInventory(GearSnapshot(listOf(item("a",0,GearCondition.REPAIR,GearCare(serviceOn=today))),listOf(kit)),today).kits.single().attentionItemIds.size==1)}
 test("legacy analytics unchanged"){check(analyzeGearInventory(GearSnapshot(listOf(item("a",care=GearCare(serviceOn=today))),listOf(kit))).kits.single().status==GearKitStatus.NO_RECORDED_ISSUES)}
 for(q in listOf("поход север елочный","М 20, лёгкий","сумки"))test("search $q"){check(filterGear(listOf(item("a")),q).size==1)}
 for(q in listOf("север палатка","!!!","а".repeat(257)))test("search rejects ${q.take(12)}"){check(filterGear(listOf(item("a")),q).isEmpty())}
 test("stable sort ties"){check(filterGear(listOf(item("b"),item("a"))).map{it.id}==listOf("a","b"))}
 test("invalid cost last"){check(filterGear(listOf(item("a",cost=-1.0),item("b",cost=1.0),item("c",cost=Double.NaN)),sort=GearSort.COST).first().id=="b")}
 test("kit search across names"){check(matchesGearKitSearch(kit,mapOf("a" to item("a")),"север зимний"))}
 test("kit missing not indexed"){check(!matchesGearKitSearch(kit,emptyMap(),"север"))}
 test("kit unrelated not indexed"){check(!matchesGearKitSearch(kit,mapOf("b" to item("b")),"север"))}
 test("planner deduplicates items"){val a=item("a");check(activePlannerGearItems(kit,listOf(a,a)).size==1)}
 test("planner excludes conflicting copies"){check(activePlannerGearItems(kit,listOf(item("a",0),item("a",1))).isEmpty())}
 test("packing identical kit copies collapse"){check(resolveGearTripSelection(listOf("k"),listOf(kit,kit),emptyList()).itemIds==listOf("a"))}
 test("packing conflicting kits unresolved"){check(resolveGearTripSelection(listOf("k"),listOf(kit,kit.copy(name="другой")),emptyList()).unresolvedKitIds==setOf("k"))}
 test("home gear date action"){check(smartTasks(0,0,0,0,0,gearDates=2)==listOf(SmartTask(SmartTaskKind.GEAR_DATES,2)))}
 test("home date unknown not fabricated"){check(smartTasks(0,0,0,0,0,gearDates=null).isEmpty())}
 test("home safety remains first"){check(smartTasks(1,0,0,0,0,gearDates=1).first().kind==SmartTaskKind.RETURN_CHECK)}
 val ai=CrossDomainAnalyticsEngine()
 val out=AiLocalRecord(AiModule.JOURNAL,"o","Выезд","", "outing",1L, fields=mapOf("kind" to "FISHING"))
 val ev=AiLocalRecord(AiModule.JOURNAL,"o","Улов","","event",fields=mapOf("eventId" to "e","outingId" to "o","eventType" to "FISHING_RESULT","fishCount" to "3"))
 val w=AiLocalRecord(AiModule.WEATHER,"w","Погода","","observation",2L,mapOf("outingId" to "o","temperatureC" to "15"))
 val gear=AiLocalRecord(AiModule.GEAR,"g","Предмет","","item",fields=mapOf("condition" to "REPAIR"))
 val knowledge=AiLocalRecord(AiModule.KNOWLEDGE,"k","Статья","",fields=mapOf("status" to KnowledgeSourceStatus.VERIFIED.label),verifiedAt=2L)
 test("AI identical outing count once"){check(ai.generateReport(listOf(out,out,ev)).totalCatches==3L)}
 test("AI conflicting outing excluded"){val r=ai.generateReport(listOf(out,out.copy(title="Другая запись"),ev));check(r.totalOutings==0&&r.totalCatches==0L)}
 test("AI blank outing excluded"){check(ai.extractOutingSummaries(listOf(out.copy(id=""))).isEmpty())}
 test("AI duplicate event unchanged"){check(ai.extractOutingSummaries(listOf(out,ev,ev)).single().catchCount==3L)}
 test("AI conflicting weather ignored"){check(ai.extractOutingSummaries(listOf(out,w,w.copy(fields=w.fields+("temperatureC" to "30")))).single().weatherTemp==null)}
 test("AI weather identical accepted"){check(ai.extractOutingSummaries(listOf(out,w,w)).single().weatherTemp==15f)}
 test("AI conflicting gear no invented alert"){check(ai.analyzeGearUsage(listOf(gear,gear.copy(fields=mapOf("condition" to "GOOD")))).maintenanceAlerts.isEmpty())}
 test("AI confirmed gear alert only once"){check(ai.analyzeGearUsage(listOf(gear,gear)).maintenanceAlerts.size==1)}
 test("AI verified and archived conflict"){check(ai.generateReport(listOf(knowledge,knowledge.copy(fields=knowledge.fields+("archived" to "true")))).epistemicStatements.none{it.category==EpistemicCategory.VERIFIED_KNOWLEDGE})}
 test("AI verified identical accepted"){check(ai.generateReport(listOf(knowledge,knowledge)).epistemicStatements.any{it.category==EpistemicCategory.VERIFIED_KNOWLEDGE})}
 test("AI self comparison rejected"){check(ai.compareOutings("o","o",listOf(out))==null)}
 val zone=ZoneOffset.UTC
 fun outing(id:String,date:LocalDate)=OutingEntity(id,OutingKind.REST,id,date.atStartOfDay(zone).toInstant().toEpochMilli())
 val rows=listOf(outing("a",today.minusDays(27)),outing("b",today.minusDays(21)),outing("c",today.minusDays(20)),outing("d",today),outing("e",today),outing("future",today.plusDays(1)),outing("previous",today.minusDays(28)))
 val summary=personalActivitySummary(rows,today,zone)
 val weeks=activityWeeks(summary,today)
 test("journal weeks are four consecutive blocks"){check(weeks.size==4&&weeks.first().start==today.minusDays(27)&&weeks.last().end==today&&weeks.zipWithNext().all{(a,b)->a.end.plusDays(1)==b.start})}
 test("journal week counts exclude outside window"){check(weeks.map{it.outings}==listOf(2,1,0,2)&&weeks.sumOf{it.outings}==summary.currentOutings)}
 test("journal active days distinct"){check(weeks.last().activeDays==1&&weeks.sumOf{it.activeDays}==summary.activeDays)}
 test("journal zero window"){check(activityWeeks(personalActivitySummary(emptyList(),today,zone),today).all{it.outings==0&&it.activeDays==0})}
 println("DALVETER cycle 025: $count scenarios passed")
}
