package ru.dikora.app.localchecks
import ru.dikora.app.data.*
import ru.dikora.app.data.core.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.journal.*
import java.time.*
import ru.dikora.app.data.search.*
import ru.dikora.app.data.ai.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.data.backup.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.data.community.*
import ru.dikora.app.ui.*
import ru.dikora.app.ui.theme.*
import java.math.BigDecimal
import java.io.*
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest
private var passed = 0
private var failed = 0
private fun test(name: String, body: () -> Unit) {
    try { body(); passed++; println("PASS $name") }
    catch (e: Exception) { failed++; System.err.println("FAIL $name: $e") }
}
private fun eq(expected: Any?, actual: Any?) = check(expected == actual) { "Expected $expected, got $actual" }
private fun d(value: String) = BigDecimal(value)
private fun item(id: String, quantity: Int) = GearItem(id, id, GearCategory.CAMPING, GearDirection.UNIVERSAL,
    null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1L, 1L)
fun main() {
    test("travel") { eq(FieldTravelEstimate(121,151), estimateFieldTravel(d("10.01"),d("5"),30)); eq(null,estimateFieldTravel(d("1"),d("0"),0)) }
    test("paper map scale") { eq("1250", mapScaleDistanceMeters(d("2.5"),50000)?.toPlainString()) }
    test("decimal parser") { eq(d("2.5"),parseFieldDecimal(" 2,5 ")); eq(null,parseFieldDecimal("1e3")) }
    test("fuel reserve computed before rounding") { eq(FieldFuelEstimate(d("0.01"),d("0.01")),estimateFieldFuel(d("0.1"),d("5"),50)) }
    test("fuel normal and invalid") { eq(FieldFuelEstimate(d("24.00"),d("30.00")),estimateFieldFuel(d("300"),d("8"),25)); eq(null,estimateFieldFuel(d("300"),d("8"),101)) }
    test("power conservative runtime") { eq(FieldPowerEstimate(d("80.00"),d("26.66")),estimateFieldPower(d("100"),d("3"),80)); eq(null,estimateFieldPower(d("100"),d("0"),80)) }
    test("known empty tasks") { check(smartTasks(0,0,0,0,0).isEmpty()) }
    test("partial safety tasks") { eq(listOf(SmartTaskKind.RETURN_CHECK,SmartTaskKind.SAFETY_UNAVAILABLE),smartTasks(2,0,0,0,0,null,-1).map { it.kind }) }
    test("unavailable safety rejects stale advice") { eq(listOf(SmartTaskKind.SAFETY_UNAVAILABLE),smartTasks(null,0,0,0,0,3,4).map { it.kind }) }
    test("home refuses ambiguous outing") { eq(HomeOutingMode.REVIEW,homeOutingMode(WorkspaceState.READY,listOf("a","a"))) }
    test("home prioritizes safety") { val health=WorkspaceHealth(WorkspaceModule.entries.associateWith { WorkspaceState.READY }); eq(HomeAction.CHECK_RETURN,prioritizeHome(HomeContext(health,2,listOf("a"),emptyList(),emptyList(),null)).first().action) }
    test("workspace missing is loading") { eq(WorkspaceState.LOADING,WorkspaceHealth(emptyMap()).state(WorkspaceModule.GEAR)) }
    test("numeric bounds") { eq(null,StoredNumbers.exactInt(2147483648L)); eq(null,StoredNumbers.exactLong(Double.NaN)); eq(null,StoredNumbers.exactLong(1.5)); eq(2L,StoredNumbers.exactLong(2.0)) }
    test("integrity unknown not clear") { eq(IntegrityLevel.PARTIAL,integrityLevel(true,false,true,false)) }
    test("coordinate validation") { check(CoordinateValidator.parse("91","0") is CoordinateInputResult.Invalid); check(CoordinateValidator.parse("-23,5","10") is CoordinateInputResult.Valid) }
    test("coordinate rounding carries minutes") { check(PlaceCoordinateFormatter.format(59.999999999,-179.999999999,CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS).startsWith("60° 00′ 00.00″ N")) }
    test("geodesy crosses date line") { val leg=OfflineGeodesy.leg(PlaceCoordinates(0.0,179.0),PlaceCoordinates(0.0,-179.0))!!; check(leg.meters in 222000.0..223000.0); eq(90.0,leg.bearingDegrees) }
    test("inventory estimate shortage") { val result=estimateGearPack(GearKit("k","kit",listOf("a"),false),listOf(item("a",2)),mapOf("a" to GearPackInput(3,500)))!!; eq(1500L,result.completeGrams); eq(1L,result.shortageUnits) }
    test("inventory conflict is unknown") { val result=estimateGearPack(GearKit("k","kit",listOf("a"),false),listOf(item("a",1),item("a",2)),mapOf("a" to GearPackInput(1,500)))!!; eq(null,result.completeGrams); eq(null,result.lines.single().shortage) }
    test("inventory analytics excludes invalid") { val result=analyzeGearInventory(GearSnapshot(listOf(item("a",-1),item("b",2)),emptyList())); eq(2L,result.totalUnits); eq(setOf("a"),result.excludedItemIds) }
    test("photo copy exact limit") { val out=ByteArrayOutputStream(); eq(3L,copyBoundedGearPhoto(ByteArrayInputStream(byteArrayOf(1,2,3)),out,3)); check(out.toByteArray().contentEquals(byteArrayOf(1,2,3))) }
    test("photo copy rejects oversized") { check(runCatching { copyBoundedGearPhoto(ByteArrayInputStream(ByteArray(4)),ByteArrayOutputStream(),3) }.exceptionOrNull() is IOException) }
    test("expedition overflow") { eq(null,plannedExpeditionEnd(Long.MAX_VALUE,1)); eq(60000L,plannedExpeditionEnd(0,1)) }
    test("expedition reserve") { eq(d("5.00"),estimateExpeditionResources(1440,2,d("2"),null,null,25)?.waterLiters) }
    test("search cache expires") { val c=ExpiringSearchCache<String>(10); c.put("x",100); eq("x",c.get(109)); eq(null,c.get(110)) }
    test("search rejects ambiguous identity") { eq(mapOf("b" to "b"),uniqueSearchRecords(listOf("a","a","b",""),{it})) }
    test("UTF8 across token boundaries") { val decoder=Utf8TokenDecoder(); val bytes="Лес 🌲".toByteArray(); eq("Лес 🌲",bytes.joinToString(""){decoder.append(byteArrayOf(it))}+decoder.finish()) }
    test("model verifies exact bytes") { val bytes="sample".toByteArray(); val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}; check(verifyModelContent(ByteArrayInputStream(bytes),bytes.size.toLong(),hash)); check(!verifyModelContent(ByteArrayInputStream(bytes+0.toByte()),bytes.size.toLong(),hash)) }
    test("network rejects lookalikes") { check(isApprovedCloudEndpoint(URL("https://openrouter.ai/api/v1/chat/completions"))); check(!isApprovedCloudEndpoint(URL("https://openrouter.ai.evil.test/api/v1/chat/completions"))); check(!isApprovedModelDownloadUrl(URL("http://huggingface.co/x"))) }
    test("storage budget and file size") { val dir=Files.createTempDirectory("dalveter-local").toFile(); try { dir.resolve("a").writeBytes(ByteArray(7)); eq(7L,inspectLocalStorage(dir).observedBytes); check(!inspectLocalStorage(dir,1).complete) } finally { dir.deleteRecursively() } }
    test("performance sample bounded") { val monitor=PerformanceMonitor(1); monitor.record("a",1); monitor.record("b",2); eq(listOf(PerformanceSample("b",2)),monitor.snapshot()) }
    test("tab back removes current") { val policy=TabHistoryPolicy(setOf("home","map","gear"),"home"); eq(TabBackStep("map",listOf("home")),policy.back(listOf("home","map","gear"),"gear")) }
    test("accessible layout") { check(preferStackedDikoraContent(500,2f)); eq(80,dikoraControlHeightDp(2f)); eq(1,dikoraGridColumns(330f,2f,3)); check(stackDikoraSection(Float.NaN,1f)) }
    extendedChecks()
    expeditionChecks()
    journalChecks()
    controlAndSafetyChecks()
    offlineDiscoveryChecks()
    archiveAndKnowledgeChecks()
    performanceAndReliabilityChecks()
    integrityAndResourceChecks()
    homeAndAdaptiveChecks()
    println("Local JVM checks: $passed passed, $failed failed")
    check(failed == 0)
}
private fun extendedChecks() {
    val deadline = 3_600_000L
    val plan = SafetyPlan(id="p", title="trip", type=SafetyTripType.HIKE, returnAt=deadline)
    test("safety boundary") { eq(SafetyDeadlineStatus.UPCOMING,classifySafetyDeadline(plan,1_799_999)); eq(SafetyDeadlineStatus.APPROACHING,classifySafetyDeadline(plan,1_800_000)); eq(SafetyDeadlineStatus.DUE_OR_OVERDUE,classifySafetyDeadline(plan,deadline)) }
    test("safety obsolete alarms") { eq(SafetyAlarmDecision.IGNORE,safetyAlarmDecision(plan,deadline-1,false,deadline)); eq(SafetyAlarmDecision.IGNORE,safetyAlarmDecision(plan,deadline,true,deadline)); eq(SafetyAlarmDecision.DELIVER,safetyAlarmDecision(plan,deadline,false,deadline)) }
    test("safety duplicate identifiers") { check(!validSafetyReminderIdentities(listOf(plan,plan))); eq(setOf("p"),obsoleteSafetyReminderIds(listOf(plan),listOf(plan.copy(returnAt=deadline+1)))) }
    test("safety notification uncertainty") { eq(SafetyReminderState.SYSTEM_UNAVAILABLE,summarizeSafetyReminderStates(listOf(SafetyReminderState.SCHEDULED_INEXACTLY,SafetyReminderState.SYSTEM_UNAVAILABLE))) }
    test("safety remaining rounds up") { eq(1L,safetyRemainingMinutes(plan,deadline-1)); eq(0L,safetyRemainingMinutes(plan,deadline)); check(safetyRemainingMinutes(plan,Long.MIN_VALUE)!! > 0) }
    val a = RouteStop("a","A",PlaceCoordinates(0.0,0.0)); val b = RouteStop("b","B",PlaceCoordinates(0.0,1.0))
    test("route loop length") { val open=calculateRouteGeometry(listOf(a,b)); val loop=calculateRouteGeometry(listOf(a,b),true); eq(2,loop.segments.size); check(kotlin.math.abs(loop.completeMeters!!-2*open.completeMeters!!)<0.001) }
    test("route missing coordinates") { val r=calculateRouteGeometry(listOf(a,b,RouteStop("c","C",null))); eq(listOf("c"),r.invalidStopIds); eq(null,r.completeMeters); check(r.knownMeters>0) }
    test("route duplicate identifiers") { eq(null,calculateRouteGeometry(listOf(a,b,a)).completeMeters) }
    test("map namespaces and online zoom") { eq(null,mapViewportStorageKey(true,"")); eq("online-osm-v1",mapViewportStorageKey(false,"abc")); eq(MapViewport(a.coordinates!!,19,0f),onlineMapViewport(MapViewport(a.coordinates,30,90f))) }
    test("restore phase transition matrix") { val allowed=setOf("PREPARING:PREPARED","PREPARING:ABORTED","PREPARED:APPLYING","PREPARED:ABORTED","APPLYING:COMMITTED","APPLYING:ROLLING_BACK","APPLYING:RECOVERY_REQUIRED","ROLLING_BACK:ROLLED_BACK","ROLLING_BACK:RECOVERY_REQUIRED","RECOVERY_REQUIRED:ROLLING_BACK"); for (from in RestoreJournalPhase.entries) for (to in RestoreJournalPhase.entries) eq("$from:$to" in allowed,from.canTransitionTo(to)) }
    test("restore checkpoint tamper detection") { val dir=Files.createTempDirectory("dalveter-restore").toFile(); try { val bytes="abc".toByteArray(); val file=dir.resolve("data.bin"); file.writeBytes(bytes); val hash=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}; val manifest=listOf(RestoreCheckpointFile("data.bin",3,hash)); check(verifyRestoreCheckpoint(dir,manifest,3).verified); file.writeText("abd"); check(!verifyRestoreCheckpoint(dir,manifest,3).verified); check(!verifyRestoreCheckpoint(dir,manifest,2).verified) } finally {dir.deleteRecursively()} }
    fun entry(id:String,title:String,body:String,status:KnowledgeSourceStatus=KnowledgeSourceStatus.NEEDS_VERIFICATION)=KnowledgeEntry(KnowledgeArticle(id,title,KnowledgeCategory.FISH,"",body,null,"","","",null,status,null,true,1),KnowledgePersonalRecord(id))
    val fish=entry("fish","Сом","Усы длинные"); val other=entry("other","Ёрш","Сомнение, длинные плавники")
    test("knowledge Unicode normalization") { eq("ерш",normalizeKnowledgeSearchText("ЁРШ")); eq("ерш",normalizeKnowledgeSearchText("Ёрш")) }
    test("knowledge exact name ranks first") { eq("fish",searchKnowledge(listOf(other,fish),"сом").first().article.id); check(searchKnowledge(listOf(fish),"!!!").isEmpty()) }
    test("knowledge identifier whole tokens") { eq(listOf("fish"),identifyKnowledgeCandidates(listOf(fish,other),"усы",null,null).map{it.entry.article.id}); check(identifyKnowledgeCandidates(listOf(other),"сом",null,null).isEmpty()) }
    test("knowledge ambiguous or withdrawn identity") { check(identifyKnowledgeCandidates(listOf(fish,fish.copy(article=fish.article.copy(title="other"))),"усы",null,null).isEmpty()); check(identifyKnowledgeCandidates(listOf(entry("x","X","усы",KnowledgeSourceStatus.WITHDRAWN)),"усы",null,null).isEmpty()) }
    test("knowledge comparison bounded") { eq(listOf("a","b","c","d"),toggleKnowledgeComparison(listOf("a","b","c","d"),"e")); eq(listOf("b"),toggleKnowledgeComparison(listOf("a","b"),"a")) }
    test("weather forecast expiry") { val w=WeatherForecast("x",100,200,"source","credit"); eq(WeatherDataStatus.CURRENT,w.status(199)); eq(WeatherDataStatus.STALE,w.status(200)); eq(WeatherDataStatus.STALE,w.status(99)) }
    val w1=WeatherObservation(id="a",observedAt=100,mapPlaceId="p",temperatureC=10.0)
    val w2=WeatherObservation(id="b",observedAt=200,mapPlaceId="p",temperatureC=20.0)
    test("weather observed statistics") { val r=summarizeWeatherObservations(listOf(w1,w2),ObservationScope(ObservationScopeKind.PLACE,"p")); eq(2,r.recordCount); eq(15.0,r.metrics.single().mean); eq(10.0,r.metrics.single().endpointDifference) }
    test("weather invalid and conflicting records") { val r=summarizeWeatherObservations(listOf(w1,w1.copy(mapPlaceId="q"),w2.copy(temperatureC=Double.NaN)),ObservationScope(ObservationScopeKind.PLACE,"p")); eq(1,r.recordCount); eq(1,r.excludedIdentityCount); check(r.metrics.isEmpty()) }
    test("community excludes linked private details") { eq("Title\n\nBody",communityTextShare(CommunityDraft(title=" Title ",body=" Body ",mapPlaceId="private",region="private",tags=listOf("private")))); eq(null,communityTextShare(CommunityDraft(title="x"))) }
    test("community warns on sharing") { eq(setOf(ShareTextWarning.COORDINATES,ShareTextWarning.CONTACT,ShareTextWarning.LINK),communityShareWarnings("55.75, 37.61 test@example.org https://example.org")) }
}

private fun expeditionChecks() {
    test("destination east across antimeridian") {
        val target = OfflineGeodesy.destination(PlaceCoordinates(0.0,179.5),90.0,111195.08)!!
        check(kotlin.math.abs(target.longitude + 179.5) < 0.00001)
        check(kotlin.math.abs(target.latitude) < 1e-8)
    }
    test("destination roundtrip distance and bearing across latitudes") {
        for (lat in listOf(-80.0,-45.0,0.0,55.0,80.0)) for (lon in listOf(-179.9,0.0,179.9)) for (bearing in listOf(0.0,45.0,90.0,180.0,270.0,359.9)) for (meters in listOf(100.0,10000.0,1000000.0)) {
            val origin=PlaceCoordinates(lat,lon); val target=OfflineGeodesy.destination(origin,bearing,meters)!!
            val leg=OfflineGeodesy.leg(origin,target)!!
            check(kotlin.math.abs(leg.meters-meters)<0.01)
            check(kotlin.math.abs(((leg.bearingDegrees!!-bearing+540)%360)-180)<0.001)
        }
    }
    test("destination validates inputs and exact poles") {
        val origin=PlaceCoordinates(55.0,37.0); val pole=PlaceCoordinates(90.0,0.0)
        eq(origin,OfflineGeodesy.destination(origin,360.0,0.0)); eq(pole,OfflineGeodesy.destination(pole,0.0,0.0)); eq(null,OfflineGeodesy.destination(pole,90.0,1.0))
        for (bad in listOf(-1.0,Double.NaN,Double.POSITIVE_INFINITY,361.0)) eq(null,OfflineGeodesy.destination(origin,bad,100.0))
        for (bad in listOf(-1.0,Double.NaN,Double.POSITIVE_INFINITY,10_000_001.0)) eq(null,OfflineGeodesy.destination(origin,0.0,bad))
        eq(null,OfflineGeodesy.destination(PlaceCoordinates(91.0,0.0),0.0,1.0))
    }
    test("route budget estimates multiplier, time and fuel together") {
        val budget=estimateFieldRouteBudget(100000.0,d("1.5"),d("60"),30,d("8"),25)!!
        eq(d("150.000"),budget.estimatedKm); eq(FieldTravelEstimate(150,180),budget.travel); eq(FieldFuelEstimate(d("12.00"),d("15.00")),budget.fuel)
    }
    test("route budget rounds up and fuel optional") {
        val budget=estimateFieldRouteBudget(1000.1,d("1"),d("1"),0,null,0)!!
        eq(d("1.001"),budget.estimatedKm); eq(61L,budget.travel.totalMinutes); eq(null,budget.fuel)
    }
    test("route budget rejects incomplete or impossible estimates") {
        for (bad in listOf(null,Double.NaN,Double.POSITIVE_INFINITY,-1.0)) eq(null,estimateFieldRouteBudget(bad,d("1"),d("1"),0,null,0))
        eq(null,estimateFieldRouteBudget(6_000_000.0,d("2"),d("60"),0,null,0)); eq(null,estimateFieldRouteBudget(1000.0,d("0.9"),d("1"),0,null,0)); eq(null,estimateFieldRouteBudget(1000.0,d("1"),d("1"),0,d("0"),0)); eq(null,estimateFieldRouteBudget(1000.0,d("1"),d("0"),0,null,0))
    }
    test("supply deficit compares reserve-inclusive target") {
        val resources=estimateExpeditionResources(2880,3,d("2"),d("1"),d("1000"),25)!!
        eq(d("15.00"),resources.waterLiters)
        val balance=compareExpeditionStock(resources.waterLiters,d("10"))!!
        eq(0,d("5").compareTo(balance.deficit)); eq(0,balance.surplus.signum())
    }
    test("supply stock surplus, exact and unknown") {
        val surplus=compareExpeditionStock(d("2"),d("3"))!!; eq(0,surplus.deficit.signum()); eq(d("1"),surplus.surplus)
        val exact=compareExpeditionStock(d("2"),d("2.00"))!!; eq(0,exact.deficit.signum()); eq(0,exact.surplus.signum())
        eq(null,compareExpeditionStock(null,d("0"))); eq(null,compareExpeditionStock(d("1"),null)); eq(null,compareExpeditionStock(d("1"),d("-1")))
    }
    test("trip packing combines kits and extras without duplication") {
        val kits = listOf(GearKit("k1","one",listOf("a","b"),false),GearKit("k2","two",listOf("b","c"),false))
        eq(GearTripSelection(listOf("a","b","c","d"),emptySet()),resolveGearTripSelection(listOf("k1","k2","k1"),kits,listOf("a","d")))
    }
    test("trip packing reports missing and conflicting kits") {
        val kit=GearKit("k","one",listOf("a"),false)
        eq(GearTripSelection(listOf("extra"),setOf("k","missing","")),resolveGearTripSelection(listOf("k","missing",""),listOf(kit,kit.copy(name="other")),listOf("extra")))
    }
    test("packing review counts conditions and shortage") {
        val kit=GearKit("k","one",listOf("a","b","c","d"),false)
        val estimate=estimateGearPack(kit,listOf(item("a",1).copy(condition=GearCondition.REPAIR),item("b",2).copy(condition=GearCondition.WORN),item("d",1)),mapOf("a" to GearPackInput(2,500),"b" to GearPackInput(1,300),"d" to GearPackInput(0,null)))!!
        val r=reviewGearPacking(estimate,1000)!!
        eq(GearWeightLimitStatus.EXCEEDED,r.limitStatus); eq(300L,r.knownExcessGrams); eq(null,r.remainingGrams); eq(1,r.repairPositions); eq(1,r.wornPositions); eq(1,r.unknownInventoryPositions); eq(1,r.shortagePositions); eq(1,r.unknownWeightPositions); eq(listOf("a","b"),r.heaviestKnown.map{it.id})
    }
    test("packing limit unknown until all weights and kits are resolved") {
        val kit=GearKit("k","one",listOf("a"),false)
        val partial=estimateGearPack(kit,listOf(item("a",1)),emptyMap())!!
        eq(GearWeightLimitStatus.UNKNOWN,reviewGearPacking(partial,1000)!!.limitStatus)
        val full=estimateGearPack(kit,listOf(item("a",1)),mapOf("a" to GearPackInput(1,500)))!!
        eq(GearWeightLimitStatus.UNKNOWN,reviewGearPacking(full,1000,1)!!.limitStatus)
        eq(500L,reviewGearPacking(full,1000)!!.remainingGrams)
        eq(GearWeightLimitStatus.WITHIN_LIMIT,reviewGearPacking(full,500)!!.limitStatus)
        eq(0L,reviewGearPacking(full,500)!!.remainingGrams)
    }
    test("packing review validates bounds and excludes unrequested repair items") {
        val e=estimateGearPack(GearKit("k","one",listOf("a"),false),listOf(item("a",0).copy(condition=GearCondition.REPAIR)),mapOf("a" to GearPackInput(0,null)))!!
        eq(0,reviewGearPacking(e,null)!!.repairPositions); eq(GearWeightLimitStatus.NOT_SET,reviewGearPacking(e,null)!!.limitStatus)
        eq(null,reviewGearPacking(e,-1)); eq(null,reviewGearPacking(e,100_000_001)); eq(null,reviewGearPacking(e,0,-1))
    }
}

private fun journalChecks() {
    val zone = ZoneId.of("Europe/Moscow")
    val today = LocalDate.of(2026,12,11)
    fun outing(id: String, date: LocalDate = today, kind: OutingKind = OutingKind.FISHING, status: OutingStatus = OutingStatus.COMPLETED): OutingEntity {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        return OutingEntity(id,kind,id,start,status=status,completedAt=if(status==OutingStatus.COMPLETED) start+3600000 else null,updatedAt=start,openSlot=null)
    }
    fun plan(id: String, vararg links: String) = PlannerPlan(id,id,PlannerTripType.FISHING,1L,60,null,"","",PlannerStatus.PLANNED,emptyList(),emptyList(),links.toList(),1L,1L)
    test("journal dashboard local date bounds and kind") {
        val rows=listOf(outing("now"),outing("edge",today.minusDays(29)),outing("old",today.minusDays(30)),outing("future",today.plusDays(1)),outing("rest",kind=OutingKind.REST))
        eq(listOf("now","edge"),selectJournalDashboard(rows,JournalDashboardPeriod.DAYS_30,OutingKind.FISHING,today,zone).outings.map{it.id})
        eq(5,selectJournalDashboard(rows,JournalDashboardPeriod.ALL,null,today,zone).outings.size)
        eq(4,selectJournalDashboard(rows,JournalDashboardPeriod.YEAR,null,today,zone).outings.size)
    }
    test("journal scope resolves identities before filters") {
        val a=outing("a"); val scope=selectJournalDashboard(listOf(a,a,outing("bad"),outing("bad",kind=OutingKind.REST),outing("")),JournalDashboardPeriod.DAYS_30,OutingKind.FISHING,today,zone)
        eq(listOf(a),scope.outings); eq(2,scope.excludedIdentities)
    }
    test("journal duration rejects missing reversed overflow and open rows") {
        val a=outing("a"); val rows=listOf(a,a,outing("b").copy(completedAt=null),outing("c").copy(completedAt=0),outing("d").copy(startedAt=Long.MIN_VALUE,completedAt=Long.MAX_VALUE),outing("e",status=OutingStatus.ACTIVE))
        eq(JournalDurationSummary(1,3,3600000,3600000,3600000),journalDurationSummary(rows))
        eq(JournalDurationSummary(0,0,null,null,null),journalDurationSummary(emptyList()))
    }
    test("journal duration aggregate overflow retains average") {
        val a=outing("a").copy(startedAt=0,completedAt=Long.MAX_VALUE)
        eq(JournalDurationSummary(2,0,null,Long.MAX_VALUE,Long.MAX_VALUE),journalDurationSummary(listOf(a,a.copy(id="b"))))
    }
    test("journal coverage deduplicates links and separates uncertain") {
        val a=outing("a"); val b=outing("b",status=OutingStatus.ACTIVE); val c=outing("c"); val e=outing("e")
        val p=plan("p","a","a","b","deleted")
        eq(JournalPlanCoverage(2,1,1,1,1,2,2),journalPlanCoverage(listOf(a,b,c,e,a),listOf(p,p,plan("q","a"),plan("bad","c"),plan("bad","other"),plan("","deleted"))))
    }
    test("journal activity comparison respects adjacent calendar windows") {
        val rows=listOf(outing("now"),outing("edge",today.minusDays(27)),outing("prev",today.minusDays(28)),outing("oldedge",today.minusDays(55)),outing("old",today.minusDays(56)),outing("future",today.plusDays(1)))
        val stats=personalActivitySummary(rows,today,zone); eq(2,stats.currentOutings); eq(2,stats.previousOutings); eq(2,stats.activeDays); eq(28,stats.dailyCounts.size)
    }
    test("journal fishing analytics distinguishes zero missing and positive") {
        val rows=listOf(outing("a"),outing("b"),outing("c"),outing("d",kind=OutingKind.REST))
        fun event(id:String,owner:String,count:Int?)=JournalEventEntity(id,owner,JournalEventType.FISHING_RESULT,id,occurredAt=1L,fishCount=count,fishSpecies="Ёрш")
        val events=listOf(event("1","a",0),event("2","b",null),event("3","c",3),event("4","d",99))
        val stats=calculateFishingAnalytics(rows,events); eq(1,stats.outingsWithRecordedCatch); eq(1,stats.outingsWithExplicitZeroCatch); eq(1,stats.outingsWithUnknownResult)
        val counts=calculateJournalStatistics(rows,events,zone); eq(3L,counts.recordedFishCount); eq(1,counts.excludedFishingResults); eq(1,counts.fishingResultsWithoutValidCount)
    }
    test("journal search normalizes whitespace and yo, review has 12 months") {
        val a=outing("a").copy(title="  ЁЛКА  лес ")
        check(matchesJournalOutingSearch(a,"елка лес")); check(!matchesJournalOutingSearch(a,"река")); val review=calculateYearReview(2026,listOf(a),emptyList(),zone); eq(12,review.monthlyCounts.size); eq(listOf(12),review.busiestMonths)
    }
}

private fun controlAndSafetyChecks() {
    test("control section fallback and isolation") { eq(ControlSection.ALL, controlSectionFromKey("old")); eq(ControlSection.DATA, controlSectionFromKey("DATA")); check(ControlSection.ALL.includes(ControlSection.PRIVACY)); check(!ControlSection.DATA.includes(ControlSection.PRIVACY)) }
    test("location permission distinction") { eq(PermissionAccess.GRANTED, locationPermissionAccess(true, false)); eq(PermissionAccess.APPROXIMATE, locationPermissionAccess(false, true)); eq(PermissionAccess.UNKNOWN, locationPermissionAccess(null, false)); eq(PermissionAccess.DENIED, locationPermissionAccess(false,false)) }
    test("notification permission precedence") { eq(PermissionAccess.DENIED, notificationPermissionAccess(true,true,false)); eq(PermissionAccess.DENIED, notificationPermissionAccess(true,false,true)); eq(PermissionAccess.UNKNOWN, notificationPermissionAccess(true,null,true)); eq(PermissionAccess.GRANTED, notificationPermissionAccess(false,null,true)) }
    test("optional storage absent vs regular root") { val dir=Files.createTempDirectory("dalveter-storage-optional").toFile(); try { val absent=inspectOptionalStorage(dir.resolve("missing")); check(absent.complete); eq(0L,absent.observedBytes); val file=dir.resolve("present"); file.writeText("123"); eq(3L,inspectOptionalStorage(file).observedBytes); check(!inspectLocalStorage(dir.resolve("missing")).complete) } finally {dir.deleteRecursively()} }
    test("storage summary partial and overflow") { val a=LocalStorageUsage(10,1,1,0,true); val b=LocalStorageUsage(20,1,1,1,false); val sum=summarizeStorageUsage(listOf(a,b)); eq(30L,sum.observedBytes); eq(1,sum.incompleteRoots); check(!sum.complete); check(summarizeStorageUsage(listOf(a)).complete); check(!summarizeStorageUsage(emptyList()).complete); check(!summarizeStorageUsage(listOf(a.copy(observedBytes=Long.MAX_VALUE),b)).complete) }
    val now=4_000_000L
    val base=SafetyPlan(id="base",title="trip",type=SafetyTripType.HIKE,returnAt=now+4_000_000, trustedContact="person", place="Озеро")
    val due=base.copy(id="due",returnAt=now); val soon=base.copy(id="soon",returnAt=now+1); val missing=base.copy(id="missing",returnAt=null); val noContact=base.copy(id="contact",trustedContact=" "); val history=base.copy(id="history",status=SafetyPlanStatus.RETURNED)
    val input=listOf(base,due,soon,missing,noContact,history)
    test("safety overview priority") { val overview=safetyPlanOverview(input,now,SafetyPlanFilter.ALL); eq(listOf("due","soon","missing","base","contact","history"),overview.plans.map{it.id}); eq(1,overview.due); eq(1,overview.approaching); eq(1,overview.missingDeadline); eq(1,overview.missingContact) }
    test("safety overview filters") { eq(listOf("due","soon","missing","contact"),safetyPlanOverview(input,now,SafetyPlanFilter.ATTENTION).plans.map{it.id}); eq(listOf("history"),safetyPlanOverview(input,now,SafetyPlanFilter.HISTORY).plans.map{it.id}); eq(5,safetyPlanOverview(input,now,SafetyPlanFilter.ACTIVE).plans.size) }
    test("only active missing place requires attention even with time and contact") {
        val noPlace = base.copy(id="no-place", place="  ")
        val overview = safetyPlanOverview(input + noPlace + history.copy(id="old",place=""), now, SafetyPlanFilter.ATTENTION)
        eq(1, overview.missingPlace)
        eq(listOf("due","soon","missing","contact","no-place"),overview.plans.map { it.id })
    }
    test("complete active plan does not require attention") {
        val overview = safetyPlanOverview(listOf(base), now, SafetyPlanFilter.ATTENTION)
        check(overview.plans.isEmpty())
        eq(0,overview.missingPlace)
    }
    test("contact and private notes excluded from safety text search") {
        val plan = base.copy(notes="скрытое")
        for (q in listOf("person", "скрытое")) eq(0,safetyPlanPage(listOf(plan),q,0).total)
        eq(1, safetyPlanPage(listOf(plan),"ОЗЕРО",0).total)
    }
    test("safety overview ambiguous identities never actionable") { val overview=safetyPlanOverview(input+due+base.copy(id=""),now,SafetyPlanFilter.ALL); eq(3,overview.ambiguousIds); eq(0,overview.due); check(overview.plans.none{it.id=="due" || it.id.isBlank()}) }
}

private fun offlineDiscoveryChecks() {
    val a=WeatherObservation(id="a", observedAt=100, mapPlaceId="p", temperatureC=0.0, humidityPercent=101)
    val b=WeatherObservation(id="b", observedAt=300, mapPlaceId="p", windSpeedMps=Double.NaN)
    val c=WeatherObservation(id="c", observedAt=100, mapPlaceId="q", temperatureC=2.0)
    test("weather quality distinguishes zero missing invalid") {
        val q=observationQuality(listOf(a,b),null,200)
        eq(2,q.records); eq(1,q.emptyRecords); eq(1,q.futureRecords)
        eq(ObservationCoverage(ObservationMetric.TEMPERATURE,1,1,0),q.metrics.first {it.metric==ObservationMetric.TEMPERATURE})
        eq(ObservationCoverage(ObservationMetric.HUMIDITY,0,1,1),q.metrics.first {it.metric==ObservationMetric.HUMIDITY})
        eq(ObservationCoverage(ObservationMetric.WIND,0,1,1),q.metrics.first {it.metric==ObservationMetric.WIND})
        check(q.metrics.all {it.valid+it.missing+it.invalid==q.records})
    }
    test("weather quality resolves identity before scope") {
        val q=observationQuality(listOf(a,a,c,c.copy(mapPlaceId="p"),b),ObservationScope(ObservationScopeKind.PLACE,"p"),200)
        eq(2,q.records); eq(2,q.excludedRows); eq(1,q.futureRecords)
    }
    test("weather empty quality does not invent data") { val q=observationQuality(emptyList(),null,200); eq(0,q.records); check(q.metrics.all {it.valid==0 && it.missing==0 && it.invalid==0}) }
    val draft=CommunityDraft(id="a", title="Ёлка", body="У озера", tags=listOf("Поход"),region="Карелия",updatedAt=10)
    test("community local multi-field query") { check(matchesCommunityDraft(draft," ЕЛКА  карелия поход ")); check(!matchesCommunityDraft(draft,"елка море")); check(matchesCommunityDraft(draft,"  ")); check(matchesCommunityDraft(draft,"полезная заметка")) }
    test("community sort keeps missing dates last") { val rows=listOf(draft,draft.copy(id="b",title="Альфа",updatedAt=20),draft.copy(id="c",updatedAt=0)); eq(listOf("b","a","c"),sortCommunityDrafts(rows,CommunityDraftSort.UPDATED).map{it.id}); eq(listOf("a","b","c"),sortCommunityDrafts(rows,CommunityDraftSort.OLDEST).map{it.id}); eq(listOf("b","a","c"),sortCommunityDrafts(rows,CommunityDraftSort.TITLE).map{it.id}) }
    test("global search normalizes Russian and Unicode spaces") { eq("елка лес",normalizeGlobalSearch("  ЁЛКА\u00a0ЛЕС ")); eq("е",normalizeGlobalSearch("е\u0308")) }
    test("global relevance exact prefix phrase and split terms") { eq(0,globalSearchRelevance("лес","Лес",emptyList())); eq(1,globalSearchRelevance("лес","Лесной",emptyList())); eq(2,globalSearchRelevance("лес","Поездка",listOf("В лес"))); eq(3,globalSearchRelevance("лес река","Лес",listOf("Река"))); eq(null,globalSearchRelevance("лес море","Лес",listOf("Река"))) }
    test("global ranking redacts email and coordinate pairs") { eq(null,globalSearchRelevance("alice@example.org","alice@example.org",emptyList())); eq(null,globalSearchRelevance("55.1234","55.1234, 37.1234",emptyList())); check(!sanitizeText("alice@example.org").contains("alice")); eq(0,globalSearchRelevance("2026-12-11","2026-12-11",emptyList())) }
    test("bounded search stable ties and limit") { val r=BoundedSearchResults<Pair<Int,String>>(2,compareBy{it.first}); r.add(2 to "first"); r.add(2 to "second"); r.add(1 to "best"); eq(listOf(1 to "best",2 to "first"),r.sorted()); check(r.truncated) }
    fun hit(key:String,title:String,time:Long?,rank:Int)=GlobalSearchResult(GlobalSearchModule.COMMUNITY,GlobalSearchTarget.COMMUNITY_DRAFT,key,key,title,"",null,null,time,null,rank)
    val hits=listOf(hit("a","Ёлка",10,0),hit("b","Альфа",20,1),hit("c","Я",null,2),hit("d","Бета",-1,3))
    test("global result sorting preserves default and unknown dates last") { eq(hits,sortGlobalSearchResults(hits,GlobalSearchSort.RELEVANCE)); eq(listOf("b","a","c","d"),sortGlobalSearchResults(hits,GlobalSearchSort.NEWEST).map{it.recordId}); eq(listOf("a","b","c","d"),sortGlobalSearchResults(hits,GlobalSearchSort.OLDEST).map{it.recordId}); eq(listOf("b","d","a","c"),sortGlobalSearchResults(hits,GlobalSearchSort.TITLE).map{it.recordId}) }
    test("global search facets retain active missing value and global errors") { eq(listOf("z","a"),searchFacetChoices(listOf("a","b","a"),"z",2)); eq(mapOf(GlobalSearchModule.ALL to "global"),searchVisibleDiagnostics(mapOf(GlobalSearchModule.ALL to "global",GlobalSearchModule.MAP to "map"),GlobalSearchModule.GEAR)); check(searchResultsLimited(setOf(GlobalSearchModule.MAP),GlobalSearchModule.ALL)); check(!searchResultsLimited(setOf(GlobalSearchModule.MAP),GlobalSearchModule.GEAR)) }
}

private fun archiveAndKnowledgeChecks() {
    fun article(id: String, body: String = "", url: String? = null, photo: String? = null, viewed: Long? = null) = KnowledgeEntry(
        KnowledgeArticle(id, "Материал $id", KnowledgeCategory.FISH, "", body, photo, "Северо-Запад, озёра", "Весна — лето", "Источник", url,
            KnowledgeSourceStatus.REFERENCE, null, true, 1), KnowledgePersonalRecord(id, lastViewedAt = viewed))
    test("knowledge content ranks above source URL, metadata still searchable") {
        val a = article("a", url = "https://example.org/плавники")
        val b = article("b", body = "Длинные плавники")
        eq(listOf("b", "a"), searchKnowledge(listOf(a,b), "плавники").map { it.article.id })
    }
    test("knowledge normalized region and season filters") {
        val a = article("a")
        eq(listOf(a), searchKnowledge(listOf(a), regionQuery = "северо запад", seasonQuery = "весна-лето"))
        check(searchKnowledge(listOf(a), regionQuery = "!!!").isEmpty())
        check(searchKnowledge(listOf(a), seasonQuery = "---").isEmpty())
    }
    test("knowledge photos exclude empty paths") {
        val entries = listOf(article("a", photo = " "), article("b", photo = "images/fish.webp"), article("c"))
        eq(listOf("b"), searchKnowledge(entries, withPhoto = true).map { it.article.id })
    }
    test("knowledge recent stable ordering and invalid dates") {
        val rows = listOf(article("c", viewed = 100), article("b", viewed = 100), article("a", viewed = 0), article("d", viewed = -1), article("e"))
        eq(listOf("b", "c"), recentKnowledge(rows).map { it.article.id }); check(recentKnowledge(rows,-1).isEmpty())
    }
    test("backup safe archive paths and bounds") {
        for (path in listOf("manifest.json", "data/gear.json", "photos/abc-1.jpg")) check(safeBackupPath(path,255,10))
        for (path in listOf("", "/x", "x/", "a//b", "a/../b", "a/./b", "C:/x", "a\\b", "a/б", "a/\u0000b", "x".repeat(256))) check(!safeBackupPath(path,255,10))
        check(!safeBackupPath("a/b/c",255,2)); check(!safeBackupPath("a",255,0))
    }
    test("backup timestamp calendar and legacy compatibility") {
        for (s in listOf("2024-02-29T12:30:00Z", "2026-01-01T10:00:00+0300", "2026-01-01T10:00:00", "2026-01-01T10:00:00.123456789+03:00")) check(validBackupTimestamp(s))
        for (s in listOf("2025-02-29T12:30:00Z", "2026-13-01T10:00:00Z", "2026-01-01T25:00:00Z", "2026-01-01T10:00:00+99:00", "1969-01-01T00:00:00Z", "2101-01-01T00:00:00Z", "2026-01-01T10:00:00.1234567890Z")) check(!validBackupTimestamp(s))
    }
    test("backup spool exact boundary and bytes") {
        val dir = Files.createTempDirectory("spool-check").toFile()
        try { val file=dir.resolve("nested/archive"); val bytes=ByteArray(65537){it.toByte()}; eq(bytes.size.toLong(),spoolBackupSnapshot(bytes.inputStream(),file,bytes.size.toLong())); check(file.readBytes().contentEquals(bytes)) } finally {dir.deleteRecursively()}
    }
    test("backup spool reads no more than one byte past limit") {
        val dir = Files.createTempDirectory("spool-check").toFile()
        try { val file=dir.resolve("archive"); var read=0; val stream=object:InputStream(){override fun read()=1; override fun read(b:ByteArray,off:Int,len:Int):Int {read+=len; b.fill(1,off,off+len); return len}}
            check(runCatching{spoolBackupSnapshot(stream,file,3)}.exceptionOrNull() is IllegalStateException); eq(4,read); check(!file.exists()) } finally {dir.deleteRecursively()}
    }
    test("backup spool rejects stalled or malformed streams") {
        val dir=Files.createTempDirectory("spool-check").toFile()
        try { for (result in listOf(0, -2, 5)) { val file=dir.resolve("archive"); val stream=object:InputStream(){override fun read()=-1; override fun read(b:ByteArray,off:Int,len:Int)=result}; check(runCatching{spoolBackupSnapshot(stream,file,3)}.exceptionOrNull() is IOException); check(!file.exists()) } } finally {dir.deleteRecursively()}
    }
    test("backup spool cleans cancelled snapshot and propagates exception") {
        val dir=Files.createTempDirectory("spool-check").toFile()
        try { val file=dir.resolve("archive"); var calls=0; val cancel=java.util.concurrent.CancellationException("cancel"); val result=runCatching {spoolBackupSnapshot(ByteArray(100).inputStream(),file,100){if(++calls==3)throw cancel}}; check(result.exceptionOrNull()===cancel); check(!file.exists()) } finally {dir.deleteRecursively()}
    }
    test("backup spool invalid limit leaves destination untouched") {
        val dir=Files.createTempDirectory("spool-check").toFile()
        try { val file=dir.resolve("archive"); file.writeText("old"); check(runCatching{spoolBackupSnapshot(byteArrayOf(1).inputStream(),file,0)}.exceptionOrNull() is IllegalArgumentException); eq("old",file.readText()) } finally {dir.deleteRecursively()}
    }
}

private fun performanceAndReliabilityChecks() {
    test("performance distinguishes thrown exception and cancellation") {
        val monitor=PerformanceMonitor(5)
        eq(42,monitor.measure("query"){42})
        val failure=IllegalStateException("private error")
        val cancelled=java.util.concurrent.CancellationException("private reason")
        check(runCatching{monitor.measure("query"){throw failure}}.exceptionOrNull()===failure)
        check(runCatching{monitor.measure("query"){throw cancelled}}.exceptionOrNull()===cancelled)
        eq(listOf(PerformanceOutcome.SUCCESS,PerformanceOutcome.FAILURE,PerformanceOutcome.CANCELLED),monitor.snapshot().map{it.outcome})
        check(!monitor.snapshot().toString().contains("private"))
    }
    test("performance successful percentile and counters") {
        val monitor=PerformanceMonitor(30)
        for (i in 1..20) monitor.record("query",i.toLong())
        monitor.record("query",900,PerformanceOutcome.FAILURE)
        monitor.record("query",1000,PerformanceOutcome.CANCELLED)
        monitor.record("other",10,PerformanceOutcome.FAILURE)
        val rows=summarizePerformance(monitor.snapshot())
        eq(PerformanceSummary("query",22,1,1,1000,10,19,20),rows[0])
        eq(PerformanceSummary("other",1,1,0,10,null,null,null),rows[1])
        monitor.clear(); check(summarizePerformance(monitor.snapshot()).isEmpty())
    }
    test("performance summary max numeric boundary") {
        eq(Long.MAX_VALUE,summarizePerformance(listOf(PerformanceSample("x",Long.MAX_VALUE))).single().p95Millis)
    }
    test("search sorting missing timestamps do not collide with max date") {
        fun hit(id:String,t:Long?,rank:Int)=GlobalSearchResult(GlobalSearchModule.COMMUNITY,GlobalSearchTarget.COMMUNITY_DRAFT,id,id,"Ёлка","",null,null,t,null,rank)
        val rows=listOf(hit("missing",null,0),hit("max",Long.MAX_VALUE,1),hit("min",1,2),hit("zero",0,3))
        eq(listOf("min","max","missing","zero"),sortGlobalSearchResults(rows,GlobalSearchSort.OLDEST).map{it.recordId})
        eq(listOf("max","min","missing","zero"),sortGlobalSearchResults(rows,GlobalSearchSort.NEWEST).map{it.recordId})
    }
    test("search precomputed title sort stable ordering at scale") {
        val rows=(0 until 3000).map { i -> GlobalSearchResult(GlobalSearchModule.COMMUNITY,GlobalSearchTarget.COMMUNITY_DRAFT,"id$i","id$i",if(i%2==0) "ЁЛКА" else "Альфа","",null,null,i.toLong(),null,i%5) }.reversed()
        val expected=rows.sortedWith(compareBy<GlobalSearchResult>{normalizeGlobalSearch(it.title)}.thenBy{it.relevance}.thenBy{it.resultKey})
        eq(expected,sortGlobalSearchResults(rows,GlobalSearchSort.TITLE))
        eq(listOf("b","a"),searchFacetChoices(listOf("a","a","c","d"),"b",2))
    }
    test("UTF8 finish idempotent and truncated sequence replaced once") {
        val decoder=Utf8TokenDecoder(); eq("",decoder.append(byteArrayOf(0xf0.toByte(),0x9f.toByte())))
        eq("\uFFFD",decoder.finish()); eq("",decoder.finish())
        check(runCatching{decoder.append(byteArrayOf(65))}.exceptionOrNull() is IllegalStateException)
    }
    test("UTF8 malformed pieces and all split positions") {
        val bytes="Лес 🌲 ёж".toByteArray()
        for(i in 0..bytes.size) { val decoder=Utf8TokenDecoder(); eq("Лес 🌲 ёж",decoder.append(bytes.copyOfRange(0,i))+decoder.append(bytes.copyOfRange(i,bytes.size))+decoder.finish()) }
        val malformed=Utf8TokenDecoder(); eq("\uFFFDA",malformed.append(byteArrayOf(0xff.toByte(),65))+malformed.finish())
    }
    test("optional storage propagates scan callback failure") {
        val dir=Files.createTempDirectory("storage-callback").toFile()
        try { val failure=IOException("callback"); var calls=0; check(runCatching{inspectOptionalStorage(dir){if(++calls==2)throw failure}}.exceptionOrNull()===failure) } finally {dir.deleteRecursively()}
    }
    test("storage ignores symbolic links and reports partial result") {
        val dir=Files.createTempDirectory("storage-symlink").toFile()
        try { val actual=dir.resolve("actual"); actual.writeBytes(ByteArray(9)); Files.createSymbolicLink(dir.resolve("alias").toPath(),actual.toPath()); val result=inspectLocalStorage(dir); eq(9L,result.observedBytes); eq(1,result.regularFiles); check(!result.complete); check(inspectOptionalStorage(dir.resolve("alias")).rootUnavailable) } finally {dir.deleteRecursively()}
    }
}

private fun integrityAndResourceChecks() {
    fun plan(id: String, links: List<String>) = PlannerPlan(id, "Trip", PlannerTripType.entries.first(), 1, 60, null, "", "", PlannerStatus.entries.first(), emptyList(), emptyList(), links, 1, 1)
    test("planner journal valid and empty links") {
        val report = inspectPlannerJournalLinks(listOf(plan("p", listOf("a")), plan("q", emptyList())), listOf("a"))
        eq(1L, report.links); eq(0L, report.missingOutings); check(!report.needsAttention)
    }
    test("planner journal source unknown distinct from empty") {
        val plans = listOf(plan("p", listOf("a")))
        eq(null, inspectPlannerJournalLinks(plans, null).missingOutings)
        eq(1L, inspectPlannerJournalLinks(plans, emptyList()).missingOutings)
    }
    test("planner journal repeats and ambiguous target") {
        val report = inspectPlannerJournalLinks(listOf(plan("p", listOf("a", "a", "", "b"))), listOf("a", "a"))
        eq(3L, report.links); eq(1L, report.repeatedReferences); eq(1L, report.invalidReferences)
        eq(1L, report.ambiguousOutings); eq(1L, report.missingOutings); check(report.needsAttention)
    }
    test("planner journal shared outing and duplicate plan identity") {
        val report = inspectPlannerJournalLinks(listOf(plan("p", listOf("a")), plan("q", listOf("a")), plan("dup", listOf("b")), plan("dup", listOf("b"))), listOf("a", "b"))
        eq(1, report.sharedOutings); eq(1, report.ambiguousPlanIds)
    }
    test("storage batch enforces global budget") {
        val dir=Files.createTempDirectory("storage-batch").toFile()
        try {
            val a=dir.resolve("a").apply{mkdir(); resolve("file").writeBytes(ByteArray(7))}
            val b=dir.resolve("b").apply{mkdir(); resolve("file").writeBytes(ByteArray(9))}
            val rows=inspectOptionalStorageBatch(listOf("a" to a,"b" to b),2).map{it.second}
            eq(2, rows.sumOf{it.inspectedEntries}); check(rows[0].complete); check(!rows[1].complete); check(rows[1].entryLimitReached)
            eq(7L, summarizeStorageUsage(rows).observedBytes)
        } finally {dir.deleteRecursively()}
    }
    test("storage batch absent optional root does not spend budget") {
        val dir=Files.createTempDirectory("storage-batch-absent").toFile()
        try { val file=dir.resolve("file").apply{writeBytes(ByteArray(3))}; val rows=inspectOptionalStorageBatch(listOf("absent" to dir.resolve("no"),"file" to file),1).map{it.second}; check(rows.all{it.complete}); eq(3L,summarizeStorageUsage(rows).observedBytes) } finally {dir.deleteRecursively()}
    }
    test("storage batch propagates cancellation before next root") {
        val dir=Files.createTempDirectory("storage-batch-cancel").toFile()
        try { var calls=0; val failure=java.util.concurrent.CancellationException(); check(runCatching{inspectOptionalStorageBatch(listOf("a" to dir.resolve("a"),"b" to dir.resolve("b"))){if(++calls==3)throw failure}}.exceptionOrNull()===failure) } finally {dir.deleteRecursively()}
    }
}

private fun homeAndAdaptiveChecks() {
    val ready = WorkspaceHealth(WorkspaceModule.entries.associateWith { WorkspaceState.READY })
    test("home retains known safety evidence when overdue count unavailable") {
        eq(listOf(HomeAction.CHECK_RETURN_APPROACHING, HomeAction.CHECK_RETURN_TIME_MISSING, HomeAction.CHECK_SAFETY_SOURCE, HomeAction.CREATE_PLAN),
            prioritizeHome(HomeContext(ready, null, emptyList(), emptyList(), emptyList(), null, 2, 3)).map { it.action })
    }
    test("home rejects safety data from unavailable source") {
        val health = WorkspaceHealth(mapOf(WorkspaceModule.SAFETY to WorkspaceState.UNAVAILABLE))
        eq(listOf(HomeAction.CHECK_SAFETY_SOURCE), prioritizeHome(HomeContext(health, 5, emptyList(), emptyList(), emptyList(), null, 2, 3)).map { it.action })
    }
    test("collapsed recommendations retain all urgent and first normal") {
        val rows = listOf(HomePriority(HomeAction.RESUME_OUTING), HomePriority(HomeAction.CHECK_RETURN), HomePriority(HomeAction.CHECK_JOURNAL_SOURCE), HomePriority(HomeAction.CREATE_PLAN))
        eq(listOf(rows[1], rows[2], rows[0]), visibleHomePriorities(rows, false)); eq(rows, visibleHomePriorities(rows, true))
        eq(emptyList<HomePriority>(), visibleHomePriorities(emptyList(), false))
    }
    test("tile grid exact gaps and limit") {
        eq(3, dikoraTileColumns(316f, 1f, 4, 100f, 8f)); eq(2, dikoraTileColumns(315f, 1f, 4, 100f, 8f))
        eq(4, dikoraTileColumns(424f, 1f, 4, 100f, 8f)); eq(2, dikoraTileColumns(424f, 1f, 2, 100f, 8f))
    }
    test("tile grid font scale") {
        eq(4, dikoraTileColumns(360f, 1f, 4, 84f, 8f)); eq(3, dikoraTileColumns(360f, 1.3f, 4, 84f, 8f)); eq(2, dikoraTileColumns(360f, 2f, 4, 84f, 8f))
        eq(1, dikoraTileColumns(240f, 2f, 2, 145f, 8f))
    }
    test("tile grid invalid constraints fallback") {
        for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, 0f, -1f)) {
            eq(1, dikoraTileColumns(invalid, 1f, 4, 100f, 8f)); eq(1, dikoraTileColumns(360f, invalid, 4, 100f, 8f)); eq(1, dikoraTileColumns(360f, 1f, 4, invalid, 8f))
        }
        eq(1, dikoraTileColumns(360f, 1f, 4, 100f, -1f)); eq(1, dikoraTileColumns(360f, 1f, 0, 100f, 8f))
    }
    test("tile grid multi-column cells fit actual width") {
        for (width in 180..840 step 10) for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f, 3f)) {
            val count = dikoraTileColumns(width.toFloat(), scale, 4, 84f, 8f)
            check(count in 1..4)
            if (count > 1) check(count * 84.0 * scale.coerceAtLeast(1f) + (count - 1) * 8 <= width + 0.0001)
        }
    }
}
