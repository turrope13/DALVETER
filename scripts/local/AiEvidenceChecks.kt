package ru.dikora.app.data.ai
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.isSafeKnowledgeSource
import ru.dikora.app.data.weather.*
fun main() {
    var passed = 0; var failed = 0
    fun test(name: String, block: () -> Unit) {
        try { block(); println("PASS $name"); passed++ }
        catch (e: Exception) { println("FAIL $name: ${e.message}"); failed++ }
    }
    test("049 shared verification metadata parity") { checkAiMetadataParity() }
    val engine = MultiDomainSearchEngine()
    val verified = KnowledgeSourceStatus.VERIFIED.label
    val base = AiLocalRecord(AiModule.KNOWLEDGE,"a","Окунь","Пресноводная рыба", "article", fields=mapOf("status" to verified), verifiedAt=100L, sourceTitle="Каталог", sourceUrl="https://example.org/fish")
    fun query(q: String, vararg rows: AiLocalRecord) = engine.search(q, rows.toList())
    fun local(q: String, vararg rows: AiLocalRecord) = AiLocalEngine().answer(q, AiMode.KNOWLEDGE, AiLaunchContext(), AiContextRead(rows.toList(),emptyList(),setOf(AiModule.KNOWLEDGE)))
    val evaluation = SpecialistEvaluation(AiExpertDomain.KNOWLEDGE,"Справочный ответ",emptyList())
    fun compose(vararg rows: AiLocalRecord) = ResponseComposer.compose(evaluation, rows.map { ScoredRecord(it,1f,emptyList()) }, AiMode.LOCAL)
    test("identical article copies count once") { check(query("окунь",base,base).size == 1) }
    test("conflicting article copies excluded") { check(query("окунь",base,base.copy(body="Иное описание")).isEmpty()) }
    test("withdrawn duplicate invalidates live copy") { check(query("окунь",base,base.copy(fields=mapOf("status" to KnowledgeSourceStatus.WITHDRAWN.label))).isEmpty()) }
    test("archive flag case insensitive") { check(query("окунь",base.copy(fields=mapOf("archived" to "TRUE"))).isEmpty()) }
    test("047 malformed archive flag rejected") { check(query("окунь",base.copy(fields=base.fields+ ("archived" to "unknown"))).isEmpty()) }
    test("047 explicit active flag accepted") { check(query("окунь",base.copy(fields=base.fields+ ("archived" to " FALSE "))).size==1) }
    test("047 withdrawn status case-insensitive") { check(query("окунь",base.copy(fields=mapOf("status" to "СНЯТ С ПУБЛИКАЦИИ"))).isEmpty()) }
    test("047 withdrawn enum alias rejected") { check(query("окунь",base.copy(fields=mapOf("status" to "WITHDRAWN"))).isEmpty()) }
    val stale = base.copy(fields=mapOf("status" to KnowledgeSourceStatus.OUTDATED.label))
    test("outdated not used in search") { check(query("окунь",stale).isEmpty()) }
    test("outdated alias not used") { check(query("окунь",stale.copy(fields=mapOf("status" to " outdated "))).isEmpty()) }
    test("outdated not used in composition") { check(compose(stale).sources.isEmpty()) }
    test("outdated direct answer not used") { check(local("окунь",stale).sources.isEmpty()) }
    test("outdated conflict not used") { check(query("окунь",stale,base).isEmpty()) }
    test("047 nonarticle excluded") { check(query("окунь",base.copy(kind="record")).isEmpty()) }
    test("047 verified missing URL insufficient") { check(compose(base.copy(sourceUrl=null)).insufficientData) }
    test("047 verified insecure URL insufficient") { check(compose(base.copy(sourceUrl="http://example.org")).insufficientData) }
    test("blank article id rejected") { check(query("окунь",base.copy(id=" ")).isEmpty()) }
    test("source URL not a topical match") { check(query("axolotl",base.copy(fields=mapOf("sourceUrl" to "https://example.org/axolotl"))).isEmpty()) }
    test("status not a topical match") { check(query("проверка",base.copy(fields=mapOf("status" to "проверка"))).isEmpty()) }
    test("scientific name searchable") { check(query("Perca fluviatilis",base.copy(fields=mapOf("scientificName" to "Perca fluviatilis"))).size==1) }
    test("empty season does not boost") { check(engine.search("окунь",listOf(base),seasonConstraint="").single().score==query("окунь",base).single().score) }
    test("composer without sources insufficient") { check(compose().insufficientData) }
    test("composer unknown status insufficient") { check(compose(base.copy(fields=emptyMap())).insufficientData) }
    test("composer missing source insufficient") { check(compose(base.copy(sourceTitle=null,sourceUrl=null)).insufficientData) }
    test("composer excludes withdrawn evidence") { check(compose(base.copy(fields=mapOf("status" to KnowledgeSourceStatus.WITHDRAWN.label))).sources.isEmpty()) }
    test("direct answer unknown status insufficient") { check(local("окунь",base.copy(fields=emptyMap())).insufficientData) }
    test("direct answer conflicting article refused") { check(local("окунь",base,base.copy(body="другой текст")).sources.isEmpty()) }
    test("direct answer source metadata not topical") { check(local("axolotl",base.copy(fields=mapOf("sourceUrl" to "https://example.org/axolotl"))).sources.isEmpty()) }
    test("direct answer plant warning by category") { val r=base.copy(title="Ландыш",body="Растение",fields=base.fields+("category" to "Растения")); check(local("ландыш",r).text.contains("съедобност")) }
    test("fishing prep no phantom source") { val r=local("Что взять на рыбалку?"); check(r.sources.isEmpty() && r.insufficientData && !r.text.contains("Финлянд") && !r.evidenceSummary.contains("проверенные карточки")) }
    test("fishing prep only real article excerpts") { val r=local("Что взять на рыбалку?",base.copy(id="gear-day-pack",title="Проверка дневного рюкзака",body="Проверить застежки")); check(r.text.contains("Проверить застежки") && !r.text.contains("Финлянд")) }
    test("direct answer valid article retained") { check(local("окунь",base).sources.single().id=="a") }
    val tent = base.copy(id="tent", title="Палатка", body="Установка в лагере")
    test("integrated inflected query returns original source") { check(local("палатками",tent).sources.single().id=="tent") }
    test("integrated ranking preserves withdrawn gate") { check(IntegratedKnowledgeLookup.search("палатками",listOf(tent.copy(fields=mapOf("status" to KnowledgeSourceStatus.WITHDRAWN.label)))).isEmpty()) }
    test("integrated ranking preserves archive gate") { check(IntegratedKnowledgeLookup.search("палатками",listOf(tent.copy(fields=tent.fields+ ("archived" to "true")))).isEmpty()) }
    test("integrated ranking rejects conflicting duplicate") { check(IntegratedKnowledgeLookup.search("палатками",listOf(tent,tent.copy(body="другой текст"))).isEmpty()) }
    test("integrated ranking does not use source labels") { check(IntegratedKnowledgeLookup.search("палатками",listOf(base.copy(sourceTitle="Палатка"))).isEmpty()) }
    test("integrated ranking requires all terms") { check(IntegratedKnowledgeLookup.search("палатками арктика",listOf(tent)).isEmpty()) }
    test("integrated ranking retains unverified warning") { check(local("палатками",tent.copy(fields=emptyMap())).insufficientData) }
    test("integrated ranking ignores non-article records") { check(IntegratedKnowledgeLookup.search("палатками",listOf(tent.copy(kind="record"))).isEmpty()) }
    test("integrated ranking refuses oversized query") { check(IntegratedKnowledgeLookup.search("а".repeat(4097),listOf(tent)).isEmpty()) }
    test("integrated ranking bounded results") { check(IntegratedKnowledgeLookup.search("палатками",(1..20).map { tent.copy(id="tent-$it") },2).size==2) }
    val offlineEngine = AiLocalEngine()
    val emptyPersonalContext = AiContextRead(emptyList(), emptyList(), emptySet(), isPersonalDataEnabled = true)
    val launchMap = AiLaunchContext(AiModule.MAP, "place-a")
    test("026 repository routing and core choose same inherited module") { check(offlineEngine.requestedModule("Подробнее", AiMode.LOCAL, launchMap, listOf("Палатка")) == AiModule.GEAR); val answer=offlineEngine.answer("Подробнее", AiMode.LOCAL, launchMap, emptyPersonalContext, listOf("Палатка")); check(answer.text.contains("GEAR") && answer.insufficientData) }
    test("026 explicit weather overrides old gear in answer") { val answer=offlineEngine.answer("А там прогноз?", AiMode.LOCAL, launchMap, emptyPersonalContext, listOf("Палатка")); check(answer.text.contains("WEATHER") && !answer.text.contains("разделу GEAR")) }
    test("026 explicit mode respected in answer") { val answer=offlineEngine.answer("Погода", AiMode.GEAR, launchMap, emptyPersonalContext); check(answer.text.contains("GEAR")) }
    test("026 inherited topic cannot bypass personal data consent") { val answer=offlineEngine.answer("Подробнее", AiMode.LOCAL, launchMap, emptyPersonalContext.copy(isPersonalDataEnabled=false), listOf("Палатка")); check(answer.text.contains("Анализ личных данных отключён") && answer.sources.isEmpty()) }
    val mapPlace = AiLocalRecord(AiModule.MAP,"place-a","Маршрут к озеру","Место", "place",fields=mapOf("category" to "Лагерь", "favorite" to "true"))
    val mapContext = AiContextRead(listOf(mapPlace),emptyList(),setOf(AiModule.MAP),isPersonalDataEnabled=true)
    test("027 route query not substituted with place citation") {val a=offlineEngine.answer("Длина маршрута",AiMode.LOCAL,launchMap,mapContext);check(a.insufficientData && a.sources.isEmpty() && a.text.contains("не геометрия маршрутов"))}
    test("027 map file question empty context honest") {val a=offlineEngine.answer("Импорт GPX",AiMode.LOCAL,launchMap,mapContext.copy(records=emptyList()));check(a.insufficientData && a.text.contains("не геометрия маршрутов"))}
    test("027 route query respects disabled privacy") {val a=offlineEngine.answer("Длина маршрута",AiMode.LOCAL,launchMap,emptyPersonalContext.copy(isPersonalDataEnabled=false));check(a.insufficientData && a.sources.isEmpty() && a.text.contains("Анализ личных данных отключён"))}
    test("027 saved places still searchable") {val a=offlineEngine.answer("Избранное",AiMode.LOCAL,launchMap,mapContext);check(a.sources.single().id=="place-a")}
    fun mapAnswer(q: String, rows: List<AiLocalRecord>, journal: Boolean = true) = offlineEngine.answer(q, AiMode.LOCAL, launchMap, AiContextRead(rows, emptyList(), if (journal) setOf(AiModule.MAP,AiModule.JOURNAL) else setOf(AiModule.MAP), true))
    test("034 map unknown count stays unknown") { val a=mapAnswer("Избранное",listOf(mapPlace)); check(a.text.contains("связанных выездов: неизвестно") && a.insufficientData) }
    test("034 hidden JOURNAL count not exposed") { val a=mapAnswer("Избранное",listOf(mapPlace.copy(fields=mapPlace.fields+("visitCount" to "987"))),false); check(a.text.contains("связанных выездов: неизвестно") && !a.text.contains("987")) }
    test("034 incomplete history cannot rank") { val a=mapAnswer("Чаще посещаемые места",listOf(mapPlace,mapPlace.copy(id="b",fields=mapPlace.fields+("visitCount" to "2")))); check(a.insufficientData && a.sources.isEmpty() && a.text.contains("неполна")) }
    test("034 malformed negative count cannot rank") { val a=mapAnswer("Редко посещаемые места",listOf(mapPlace.copy(fields=mapPlace.fields+("visitCount" to "-1")))); check(a.insufficientData && a.sources.isEmpty()) }
    test("034 confirmed zero is distinct from unknown") { val a=mapAnswer("Редко посещаемые места",listOf(mapPlace.copy(fields=mapPlace.fields+("visitCount" to "0")))); check(a.sources.single().id=="place-a" && a.text.contains("связанных выездов: 0")) }
    test("034 contradictory favorite records excluded") { val a=mapAnswer("Избранное",listOf(mapPlace,mapPlace.copy(title="Иное место"))); check(a.sources.isEmpty() && a.insufficientData) }
    test("034 identical place copies count once") { val a=mapAnswer("Избранное",listOf(mapPlace,mapPlace)); check(a.sources.size==1) }
    test("037 backup guidance does not invent local archive status") { val a=offlineEngine.answer("Где моя резервная копия?",AiMode.LOCAL,launchMap,mapContext);check(a.insufficientData && a.sources.isEmpty() && a.text.contains("не видит") && a.text.contains("Восстановление пока отключено")) }
    test("037 backup explicit query overrides prior map topic") { val a=offlineEngine.answer("Как проверить backup?",AiMode.LOCAL,launchMap,mapContext,listOf("Длина маршрута"));check(a.text.contains("Проверить архив") && a.sources.isEmpty()) }
    test("037 backup no personal warnings or records exposed") { val a=offlineEngine.answer("Резервное копирование дневника",AiMode.DATA,launchMap,mapContext.copy(warnings=listOf("private-data-987"),isPersonalDataEnabled=false));check(a.sources.isEmpty() && !a.evidenceSummary.contains("private-data-987") && !a.text.contains("Маршрут к озеру")) }
    test("037 backup morphology and ordinary reserve supplies distinct") { check(AiTopicRouting.isBackupQuery("создание резервных копий"));check(AiTopicRouting.isBackupQuery("БЭКАП"));check(!AiTopicRouting.isBackupQuery("резервные запасы воды"));check(!AiTopicRouting.isBackupQuery("копия карты")) }
    val linkedPlan = AiLocalRecord(AiModule.PLANNER,"trip","Поездка","План","plan", fields=mapOf("safetyPlanIds" to "missing-safety", "knowledgeArticleIds" to "missing-article"))
    fun integrity(rows:List<AiLocalRecord>, modules:Set<AiModule>, warnings:List<String> = emptyList()) = offlineEngine.insights(AiContextRead(rows,warnings,modules,true)).filter { it.insightKey == "intelligence:link-integrity" }.singleOrNull()
    test("038 SAFETY audit independent of KNOWLEDGE permission") { val a=integrity(listOf(linkedPlan),setOf(AiModule.PLANNER,AiModule.SAFETY));check(a!=null && a.text.contains("PLANNER→SAFETY") && !a.text.contains("PLANNER→KNOWLEDGE")) }
    test("038 KNOWLEDGE audit independent of SAFETY permission") { val a=integrity(listOf(linkedPlan),setOf(AiModule.PLANNER,AiModule.KNOWLEDGE));check(a!=null && a.text.contains("PLANNER→KNOWLEDGE") && !a.text.contains("PLANNER→SAFETY")) }
    test("038 unavailable SAFETY is not a missing target") { check(integrity(listOf(linkedPlan),setOf(AiModule.PLANNER,AiModule.SAFETY),listOf("SAFETY: unavailable"))==null) }
    test("038 unavailable planner suppresses both audits") { check(integrity(listOf(linkedPlan),setOf(AiModule.PLANNER,AiModule.SAFETY,AiModule.KNOWLEDGE),listOf("PLANNER: unavailable"))==null) }
    test("038 available safety target not reported missing") { val a=integrity(listOf(linkedPlan,AiLocalRecord(AiModule.SAFETY,"missing-safety","Безопасность","План","safety-plan")),setOf(AiModule.PLANNER,AiModule.SAFETY));check(a!=null && a.text.contains("не найдено") && !a.text.contains("PLANNER→SAFETY")) }
    val countedPlan = linkedPlan.copy(fields=linkedPlan.fields + mapOf("status" to "PLANNED", "taskCount" to "3", "pendingTasks" to "2"))
    fun checklistInsight(vararg rows: AiLocalRecord) = offlineEngine.insights(AiContextRead(rows.toList(),emptyList(),setOf(AiModule.PLANNER),true)).single { it.insightKey == "planner:unfinished-plans" }
    test("039 confirmed pending tasks counted") { check(checklistInsight(countedPlan).text.contains("2 пункт(ов)")) }
    test("039 missing counts unknown") { val a=checklistInsight(linkedPlan); check(a.insufficientData && a.text.contains("неизвестно")) }
    test("039 partial count not treated as complete") { val a=checklistInsight(countedPlan,linkedPlan.copy(id="other")); check(a.insufficientData && a.text.contains("неизвестно")) }
    test("039 negative pending count rejected") { check(checklistInsight(countedPlan.copy(fields=countedPlan.fields+("pendingTasks" to "-1"))).text.contains("неизвестно")) }
    test("039 pending above total rejected") { check(checklistInsight(countedPlan.copy(fields=countedPlan.fields+("pendingTasks" to "4"))).text.contains("неизвестно")) }
    test("039 confirmed zero remains zero") { check(checklistInsight(countedPlan.copy(fields=countedPlan.fields+("pendingTasks" to "0"))).text.contains("0 пункт(ов)")) }
    val historyPlan=linkedPlan.copy(fields=mapOf("kitIds" to "kit", "linkedOutingIds" to "out"))
    val historyKit=AiLocalRecord(AiModule.GEAR,"kit","Поход","Комплект","kit",fields=mapOf("itemIds" to "item"))
    val historyItem=AiLocalRecord(AiModule.GEAR,"item","Компас","Предмет","item")
    val historicOuting=AiLocalRecord(AiModule.JOURNAL,"out","Выезд","История","outing",fields=mapOf("actualGearItemIds" to "item,deleted", "actualGearKitId" to "old"))
    fun gearComparison(rows:List<AiLocalRecord>, modules:Set<AiModule> = setOf(AiModule.GEAR,AiModule.JOURNAL,AiModule.PLANNER)) = offlineEngine.insights(AiContextRead(rows,emptyList(),modules,true)).singleOrNull { it.insightKey=="intelligence:planned-vs-recorded-gear" }
    val historyRows=listOf(historyPlan,historyKit,historyItem,historicOuting)
    test("040 historical removed item still counted") { val a=gearComparison(historyRows);check(a!=null && a.text.contains("2 item-ссылок в исторических") && a.text.contains("совпали в соответствующих парах 1")) }
    test("040 missing kit not counted as empty") { check(gearComparison(historyRows.filterNot{it.id=="kit"})==null) }
    test("040 unknown kit members not counted as empty") { check(gearComparison(historyRows.map{if(it.id=="kit")it.copy(fields=emptyMap())else it})==null) }
    test("040 missing live member not silently discarded") { check(gearComparison(historyRows.filterNot{it.id=="item"})==null) }
    test("040 conflicting kit refused") { check(gearComparison(historyRows+historyKit.copy(title="другой"))==null) }
    test("040 missing permission prevents history comparison") { check(gearComparison(historyRows,setOf(AiModule.GEAR,AiModule.PLANNER))==null) }
    test("040 duplicate outing references counted once") { val a=gearComparison(historyRows.map{if(it.id=="trip") it.copy(fields=it.fields+("linkedOutingIds" to "out,out"))else it});check(a!=null && a.text.contains("Для 1 связанных")) }
    test("040 empty recorded kit distinct from unknown history") { val a=gearComparison(historyRows.map{if(it.id=="out")it.copy(fields=mapOf("actualGearItemIds" to "", "actualGearKitId" to "old"))else it});check(a!=null && a.text.contains("0 item-ссылок в исторических")) }
    val fishingOuting=AiLocalRecord(AiModule.JOURNAL,"f","Рыбалка","Дневник","outing",date=1L,fields=mapOf("kind" to "FISHING","status" to "COMPLETED"))
    val fishEvent=AiLocalRecord(AiModule.JOURNAL,"f","Улов","Дневник","event",date=2L,fields=mapOf("eventId" to "e1","outingId" to "f","eventType" to "FISHING_RESULT","fishCount" to "3"))
    fun journalAnswer(q:String,rows:List<AiLocalRecord>)=offlineEngine.answer(q,AiMode.LOCAL,AiLaunchContext(AiModule.JOURNAL),AiContextRead(rows,emptyList(),setOf(AiModule.JOURNAL),true))
    fun catchAnswer(rows:List<AiLocalRecord>)=journalAnswer("Сколько рыбы я поймал?",rows)
    test("041 fishing outing count not catch count") { check(journalAnswer("Сколько рыбалок было?",listOf(fishingOuting,fishEvent)).text.contains("сохранено 1 выезд")) }
    test("041 catch count from journal") { check(catchAnswer(listOf(fishingOuting,fishEvent)).text.contains("суммарно 3 экземпляр")) }
    test("041 unknown not zero") { check(catchAnswer(listOf(fishingOuting)).text.contains("Неизвестный улов не равен нулю")) }
    test("041 explicit zero valid") { check(catchAnswer(listOf(fishingOuting,fishEvent.copy(fields=fishEvent.fields+ ("fishCount" to "0")))).text.contains("суммарно 0 экземпляр")) }
    test("041 negative invalid") { check(catchAnswer(listOf(fishingOuting,fishEvent.copy(fields=fishEvent.fields+ ("fishCount" to "-3")))).sources.isEmpty()) }
    test("041 identical events collapsed") { check(catchAnswer(listOf(fishingOuting,fishEvent,fishEvent)).text.contains("суммарно 3 экземпляр")) }
    test("041 cross-parent duplicate rejected") { check(catchAnswer(listOf(fishingOuting,fishEvent,fishEvent.copy(id="other"))).sources.isEmpty()) }
    test("041 wrong event type excluded") { check(catchAnswer(listOf(fishingOuting,fishEvent.copy(fields=fishEvent.fields+ ("eventType" to "NOTE")))).sources.isEmpty()) }
    test("041 catch sum long") { val large=fishEvent.copy(fields=fishEvent.fields+ ("fishCount" to Int.MAX_VALUE.toString()));check(catchAnswer(listOf(fishingOuting,large,large.copy(fields=large.fields+ ("eventId" to "e2")))).text.contains("4294967294")) }
    test("041 incomplete events indicated") { check(catchAnswer(listOf(fishingOuting.copy(fields=fishingOuting.fields+ ("eventsIncomplete" to "true")),fishEvent)).text.contains("итог неполный")) }
    test("041 personal catch respects privacy") { val a=offlineEngine.answer("Сколько рыбы я поймал?",AiMode.LOCAL,AiLaunchContext(),emptyPersonalContext.copy(isPersonalDataEnabled=false));check(a.sources.isEmpty() && a.text.contains("Анализ личных данных отключён")) }
    val cross = CrossDomainAnalyticsEngine()
    fun report(vararg rows: AiLocalRecord) = cross.generateReport(rows.toList())
    fun summary(vararg rows: AiLocalRecord) = cross.extractOutingSummaries(rows.toList()).single()
    val w = AiLocalRecord(AiModule.WEATHER,"w","Погода","","observation",date=3L,fields=mapOf("outingId" to "f","temperatureC" to "12","pressureHpa" to "1000"))
    test("042 cross engine unknown kind not fishing") { check(report(fishingOuting.copy(fields=emptyMap()),fishEvent).outingsWithKnownCatch==0) }
    test("042 cross engine wrong kind rejected") { check(report(fishingOuting.copy(fields=mapOf("kind" to "HUNTING")),fishEvent).totalCatches==0L) }
    test("042 cross engine mismatched owner rejected") { check(report(fishingOuting,fishEvent.copy(id="other")).totalCatches==0L) }
    test("042 cross engine blank event ID rejected") { check(report(fishingOuting,fishEvent.copy(fields=fishEvent.fields-"eventId")).totalCatches==0L) }
    test("042 cross engine event identity resolved before scope") { check(report(fishingOuting,fishEvent,fishEvent.copy(id="other")).outingsWithKnownCatch==0) }
    test("042 cross engine exact copies count once") { check(report(fishingOuting,fishEvent,fishEvent).totalCatches==3L) }
    test("042 cross engine explicit zero") { val r=report(fishingOuting,fishEvent.copy(fields=fishEvent.fields+("fishCount" to "0")));check(r.totalCatches==0L&&r.outingsWithKnownCatch==1) }
    test("042 cross engine negative count unknown") { check(report(fishingOuting,fishEvent.copy(fields=fishEvent.fields+("fishCount" to "-1"))).outingsWithKnownCatch==0) }
    test("042 cross engine long aggregate") { val e=fishEvent.copy(fields=fishEvent.fields+("fishCount" to Int.MAX_VALUE.toString()));check(report(fishingOuting,e,e.copy(fields=e.fields+("eventId" to "e2"))).totalCatches==4294967294L) }
    test("042 incomplete catch distinguished from complete") { val r=report(fishingOuting,fishEvent,fishEvent.copy(fields=fishEvent.fields+("eventId" to "e2")-"fishCount"));check(r.totalCatches==3L && r.fishingOutingsWithIncompleteCatch==1) }
    test("042 producer incomplete flag respected") { check(!summary(fishingOuting.copy(fields=fishingOuting.fields+("eventsIncomplete" to "true")),fishEvent).catchComplete) }
    test("042 animal species excluded from fish ranking") { check(report(fishingOuting,fishEvent.copy(fields=fishEvent.fields+("animalSpecies" to "Лось"))).speciesStats.isEmpty()) }
    test("042 equivalent fish names merged") { val e=fishEvent.copy(fields=fishEvent.fields+("fishSpecies" to "Ёрш"));val r=report(fishingOuting,e,e.copy(fields=e.fields+mapOf("eventId" to "e2","fishSpecies" to "ерш")));check(r.speciesStats.single().totalCount==6L) }
    test("042 weather physical range checked") { check(summary(fishingOuting,fishEvent,w.copy(fields=w.fields+("temperatureC" to "1000"))).weatherTemp==null) }
    test("042 simultaneous conflicting weather unknown") { check(summary(fishingOuting,fishEvent,w,w.copy(id="w2",fields=w.fields+("temperatureC" to "13"))).weatherTemp==null) }
    test("042 simultaneous agreeing pressure retained") { check(summary(fishingOuting,fishEvent,w,w.copy(id="w2",fields=w.fields+("temperatureC" to "13"))).weatherPressure==1000f) }
    test("042 latest invalid observation ignored") { check(summary(fishingOuting,fishEvent,w,w.copy(id="w2",date=4L,fields=mapOf("outingId" to "f","temperatureC" to "NaN"))).weatherTemp==12f) }
    val full=summary(fishingOuting,fishEvent,w)
    test("042 duplicated outings do not inflate weather sample") { check(cross.analyzeWeatherCorrelation(List(5){full}).sampleSize==1) }
    test("042 separate weather sample counts") { val rows=(1..6).map { full.copy(id="$it",weatherPressure=if(it<=3)1000f else null,weatherTemp=if(it>3)12f else null) };check(!cross.analyzeWeatherCorrelation(rows).isSampleSufficient) }
    test("042 five same metric samples sufficient") { check(cross.analyzeWeatherCorrelation((1..5).map{full.copy(id="$it")}).isSampleSufficient) }
    test("042 incomplete catch excluded from weather correlation") { check(cross.analyzeWeatherCorrelation(listOf(full.copy(catchComplete=false))).sampleSize==0) }
    test("042 cross report unknown catch text") { check(journalAnswer("Статистика выездов",listOf(fishingOuting)).text.contains("Количество рыбы неизвестно")) }
    test("042 cross report explicit zero text") { check(journalAnswer("Статистика выездов",listOf(fishingOuting,fishEvent.copy(fields=fishEvent.fields+("fishCount" to "0")))).text.contains("Записанное количество рыб: 0")) }
    test("042 refuse arbitrary comparison from three outings") { check(journalAnswer("Сравни выезды",listOf(fishingOuting,fishingOuting.copy(id="b"),fishingOuting.copy(id="c"))).text.contains("не буду выбирать произвольные")) }
    test("042 disabled weather data not used") { val a=journalAnswer("Статистика выездов",listOf(fishingOuting,fishEvent,w));check(!a.text.contains("1000.0")) }
    test("043 global search help local and source-free") { val a=offlineEngine.answer("Как работает глобальный поиск?",AiMode.LOCAL,launchMap,mapContext);check(a.sources.isEmpty()&&a.text.contains("40 результатов")&&a.text.contains("не вижу текущую выдачу")) }
    test("043 search help ignores private context") { val a=offlineEngine.answer("Почему в глобальном поиске нет записей?",AiMode.DATA,launchMap,mapContext.copy(warnings=listOf("secret-private-test")));check(a.sources.isEmpty()&&!a.text.contains("secret-private-test")&&a.text.contains("Повтор",true)) }
    test("043 ordinary personal search not intercepted") { check(!AiTopicRouting.isFixedAppHelp("Найди мои выезды")&&!AiTopicRouting.isFixedAppHelp("поиск рыбы")) }
    test("043 explicit feature help triggers fixed routing") { check(AiTopicRouting.isFixedAppHelp("Где глобальный поиск?")&&AiTopicRouting.isFixedAppHelp("Как пользоваться глобальным поиском?")) }
    test("043 backup help still fixed") {check(AiTopicRouting.isFixedAppHelp("Как проверить резервную копию?"))}
    test("044 navigation help is source free") { val a=offlineEngine.answer("Как проверить отклонение от маршрута?",AiMode.LOCAL,launchMap,mapContext);check(a.sources.isEmpty()&&a.text.contains("не дольше минуты")&&a.text.contains("не реально пройденный путь")) }
    test("044 map coverage help no tile claim") { val a=offlineEngine.answer("Как проверить покрытие карты?",AiMode.DATA,launchMap,mapContext);check(a.sources.isEmpty()&&a.text.contains("не подтверждает наличие тайлов")) }
    test("044 personal route query not intercepted") { check(!AiTopicRouting.isFixedAppHelp("Какое отклонение от моего маршрута сейчас?")&&!AiTopicRouting.isFixedAppHelp("Длина маршрута")) }
    test("044 navigation local routing matches answer") { check(AiTopicRouting.isFixedAppHelp("Что такое отклонение от маршрута?")&&AiTopicRouting.isFixedAppHelp("Почему покрытие карты не подтверждено?")) }
    test("044 help does not leak context") { val a=offlineEngine.answer("Как проверить покрытие карты?",AiMode.LOCAL,launchMap,mapContext.copy(warnings=listOf("private-test-044")));check(!a.text.contains("private-test-044")&&a.insufficientData) }
    val safetyList = AiLocalRecord(AiModule.SAFETY,"group-a","Чек-лист","Памятка","safety-checklist",fields=mapOf("count" to "3","unchecked" to "1"))
    fun safetyInsight(vararg rows:AiLocalRecord)=offlineEngine.insights(AiContextRead(rows.toList(),emptyList(),setOf(AiModule.SAFETY),true)).single { it.insightKey=="intelligence:safety-status" }
    fun safetyAnswer(vararg rows:AiLocalRecord)=offlineEngine.answer("Покажи чек-листы безопасности",AiMode.SAFETY,AiLaunchContext(AiModule.SAFETY),AiContextRead(rows.toList(),emptyList(),setOf(AiModule.SAFETY),true))
    test("045 safety verified checklist count") { check(safetyInsight(safetyList).text.contains("1 пунктов без отметки")) }
    test("045 safety absent counter unknown") { check(safetyInsight(safetyList.copy(fields=mapOf("count" to "3"))).text.contains("неизвестно")) }
    test("045 safety negative count unknown") { check(safetyInsight(safetyList.copy(fields=mapOf("count" to "3","unchecked" to "-1"))).text.contains("неизвестно")) }
    test("045 safety impossible count unknown") { check(safetyInsight(safetyList.copy(fields=mapOf("count" to "3","unchecked" to "4"))).text.contains("неизвестно")) }
    test("045 safety duplicates unknown") { check(safetyInsight(safetyList,safetyList).text.contains("неизвестно")) }
    test("045 safety long total") { val row=safetyList.copy(fields=mapOf("count" to "2147483647","unchecked" to "2147483647"));check(safetyInsight(row,row.copy(id="other")).text.contains("4294967294")) }
    test("045 safety zero known") { check(safetyInsight(safetyList.copy(fields=mapOf("count" to "3","unchecked" to "0"))).text.contains("0 пунктов без отметки")) }
    test("045 safety missing checklist in answer") { check(safetyAnswer(safetyList.copy(fields=emptyMap())).text.contains("неизвестно")) }
    test("045 safety direct valid checklist") { check(safetyAnswer(safetyList).text.contains("не отмечено 1 из 3")) }
    test("045 safety checklist routes explicitly") { check(offlineEngine.requestedModule("Покажи чек-листы безопасности",AiMode.LOCAL,AiLaunchContext())==AiModule.SAFETY) }
    test("045 generic planner checklist routing preserved") { check(offlineEngine.requestedModule("Покажи чек-лист подготовки",AiMode.LOCAL,AiLaunchContext())==AiModule.PLANNER) }
    test("045 actual danger warning retained") { val a=offlineEngine.answer("Опасность, я потерялся",AiMode.SAFETY,AiLaunchContext(AiModule.SAFETY),AiContextRead(listOf(safetyList),emptyList(),setOf(AiModule.SAFETY),true));check(a.text.contains("экстренные службы")&&a.sources.isEmpty()) }
    val prepPlan = countedPlan.copy(fields=countedPlan.fields + mapOf("kitIds" to "kit", "gearPreparationAvailable" to "true", "gearCheckedIds" to "item", "gearPackedIds" to "item"))
    val prepItem = historyItem.copy(fields=mapOf("quantity" to "1", "condition" to "GOOD"))
    fun prepAnswer(plan:AiLocalRecord=prepPlan, gear:List<AiLocalRecord> = listOf(historyKit,prepItem), allowed:Boolean=true) =
        offlineEngine.answer("Покажи подготовку",AiMode.TRIP,AiLaunchContext(AiModule.PLANNER),AiContextRead(listOf(plan)+gear,emptyList(),if(allowed) setOf(AiModule.PLANNER,AiModule.GEAR) else setOf(AiModule.PLANNER),true))
    test("046 checked packed separate") { check(prepAnswer().text.contains("проверено 1/1, упаковано 1/1")) }
    test("046 zero stock not packed") { check(prepAnswer(gear=listOf(historyKit,prepItem.copy(fields=prepItem.fields+("quantity" to "0")))).text.contains("проверено 0/1, упаковано 0/1; недоступных позиций: 1")) }
    test("046 missing member remains in denominator") { check(prepAnswer(gear=listOf(historyKit)).text.contains("упаковано 0/1; недоступных позиций: 1")) }
    test("046 conflicting member not selected arbitrarily") { check(prepAnswer(gear=listOf(historyKit,prepItem,prepItem.copy(title="другой"))).text.contains("недоступных позиций: 1")) }
    test("046 missing kit cannot imply empty selection") { check(prepAnswer(gear=listOf(prepItem)).text.contains("состав комплектов не подтверждён")) }
    test("046 extra selection does not mean packed") { val p=prepPlan.copy(fields=prepPlan.fields+mapOf("kitIds" to "", "gearSelectedIds" to "item","gearPackedIds" to "","gearCheckedIds" to ""));check(prepAnswer(p).text.contains("проверено 0/1, упаковано 0/1")) }
    test("046 stale marks not selection") { check(prepAnswer(prepPlan.copy(fields=prepPlan.fields+("kitIds" to ""))).text.contains("предметы для подготовки не выбраны")) }
    test("046 unknown sidecar not zero") { check(prepAnswer(prepPlan.copy(fields=prepPlan.fields-"gearPreparationAvailable")).text.contains("отметки подготовки PLANNER недоступны")) }
    test("046 disabled gear no title exposure") { val a=prepAnswer(gear=listOf(historyKit.copy(title="PRIVATE-KIT-046"),prepItem),allowed=false);check(!a.text.contains("PRIVATE-KIT-046") && a.text.contains("GEAR не загружен")) }
    test("046 repair status explicit") { check(prepAnswer(gear=listOf(historyKit,prepItem.copy(fields=prepItem.fields+("condition" to "REPAIR")))).text.contains("требуют ремонта: 1")) }
    test("048 verified hostless HTTPS insufficient") { check(compose(base.copy(sourceUrl="https://")).insufficientData) }
    test("048 verified credentials HTTPS insufficient") { check(compose(base.copy(sourceUrl="https://user:pw@example.org")).insufficientData) }
    test("048 verified unusual port insufficient") { check(compose(base.copy(sourceUrl="https://example.org:8080/a")).insufficientData) }
    test("048 verified invalid URL insufficient") { check(compose(base.copy(sourceUrl="https://example.org/a b")).insufficientData) }
    val instant = System.currentTimeMillis()
    val loc = WeatherLocation("loc", "Лес")
    val fc = WeatherForecast("loc", instant-5000, instant+600000, "Провайдер", "Автор",
        WeatherForecastPoint(instant-30000, temperatureC=21.5))
    fun records(f:WeatherForecast, places:List<WeatherLocation> = listOf(loc)) =
        forecastContext(WeatherLoadResult.Success(places, emptyList(), listOf(f)), instant)
    fun weatherAnswer(rows:List<AiLocalRecord>, q:String="Прогноз сейчас") =
        AiLocalEngine().answer(q, AiMode.LOCAL, AiLaunchContext(), AiContextRead(rows,emptyList(),setOf(AiModule.WEATHER),true))
    val valid = records(fc)
    test("051 exact weather sample and credit") { val a=weatherAnswer(valid); check(!a.insufficientData && a.text.contains("21.5") && a.text.contains("Автор") && a.text.contains(aiForecastTime(instant-30000))) }
    test("051 old sample never enters dialogue") { val r=records(fc.copy(current=fc.current!!.copy(time=instant-7200001)));check(!r.single().body.contains("21.5") && weatherAnswer(r).insufficientData) }
    test("051 stale cache never enters dialogue") { check(!records(fc.copy(validUntil=instant)).single().body.contains("21.5")) }
    test("051 future sample labelled hourly") { val r=records(fc.copy(current=null,hourly=listOf(WeatherForecastPoint(instant+30000,windSpeedMps=0.0))));check(weatherAnswer(r).text.contains("Почасовой прогноз") && r.single().body.contains("0.0 м/с")) }
    test("051 tomorrow never substitutes current values") { val a=weatherAnswer(valid,"Прогноз на завтра");check(a.insufficientData && a.sources.isEmpty() && !a.text.contains("21.5")) }
    test("051 ambiguous owners") { check(records(fc,listOf(loc,loc)).isEmpty()) }
    test("051 ambiguous forecasts") { check(weatherAnswer(valid+valid).sources.isEmpty()) }
    test("051 expiry rechecked after read") { check(weatherAnswer(valid.map{it.copy(fields=it.fields+("validUntil" to instant.toString()))}).insufficientData) }
    test("051 invalid sample time refused") { check(weatherAnswer(valid.map{it.copy(fields=it.fields+("sampleAt" to "invalid"))}).sources.isEmpty()) }
    test("051 missing owner") { check(records(fc,emptyList()).isEmpty()) }
    test("051 missing permission") { val r=AiLocalEngine().answer("Прогноз сейчас",AiMode.LOCAL,AiLaunchContext(),AiContextRead(valid,emptyList(),emptySet()));check(!r.text.contains("21.5")) }
    val otherArticle=base.copy(id="other",title="Лещ",body="Сведения о леще")
    fun selected(vararg rows:AiLocalRecord) = AiLocalEngine().answer("Лещ",AiMode.KNOWLEDGE,AiLaunchContext(AiModule.KNOWLEDGE,base.id),AiContextRead(rows.toList(),emptyList(),setOf(AiModule.KNOWLEDGE)))
    test("054 article context takes priority over incidental hits") { check(selected(base,otherArticle).sources.single().id==base.id) }
    test("054 deleted selection no unrelated substitution") { check(selected(otherArticle).sources.isEmpty()) }
    test("054 ambiguous selection no substitution") { check(selected(base,base.copy(body="Конфликт"),otherArticle).sources.isEmpty()) }
    test("054 withdrawn selection no substitution") { check(selected(base.copy(fields=mapOf("archived" to "true")),otherArticle).sources.isEmpty()) }
    test("054 unsafe link invisible") { val a=selected(base.copy(sourceUrl="https://secret:pwd@example.org"));check(a.insufficientData && !a.text.contains("secret")) }
    test("054 default question shows actual scope") {
        val a=AiLocalEngine().answer("Что подтверждают источники этой статьи? Укажи, какие сведения требуют проверки.",AiMode.LOCAL,AiLaunchContext(AiModule.KNOWLEDGE,base.id),AiContextRead(listOf(base.copy(fields=base.fields+("evidenceScope" to "Таксономия (2026-07-07)")),otherArticle),emptyList(),setOf(AiModule.KNOWLEDGE)))
        check(a.sources.single().id==base.id && a.text.contains("Таксономия") && a.text.contains("отдельной сверки"))
    }
    test("054 no scope invented") { check(selected(base).text.contains("область проверки не указана")) }
    test("054 scope not searchable as topic") { check(local("аксолотль",base.copy(fields=base.fields+("evidenceScope" to "аксолотль"))).sources.isEmpty()) }
    val libraryRows=(1..684).map { base.copy(id="book-$it",title="Материал $it") }
    val startArticle=AiLaunchContext(AiModule.KNOWLEDGE,"book-684")
    val placeRow=AiLocalRecord(AiModule.MAP,base.id,"Озеро","Берег","place")
    val evidenceCtx=AiContextRead(listOf(otherArticle,placeRow,base),emptyList(),setOf(AiModule.KNOWLEDGE,AiModule.MAP),true)
    test("057 all 684 accessible") { check(boundedContext(libraryRows,AiLaunchContext(),null,mutableListOf())==libraryRows) }
    test("057 selected article first even after old limit") { check(boundedContext(libraryRows,startArticle,null,mutableListOf()).first().id=="book-684") }
    test("057 independent private cap and warning") {
        val notes=mutableListOf<String>()
        val r=boundedContext(libraryRows+(1..610).map { placeRow.copy(id="p$it") },AiLaunchContext(),null,notes)
        check(r.size==1284 && notes.single().startsWith("MAP"))
    }
    test("057 journal siblings preserved") {
        val main=placeRow.copy(module=AiModule.JOURNAL,kind="outing")
        val related=listOf(main,main.copy(kind="event"),main.copy(kind="event",title="Запись"))
        check(boundedContext(related,AiLaunchContext(AiModule.JOURNAL,main.id),null,mutableListOf())==related)
    }
    test("057 catalog bound and pinned id") {
        val many=(1..2010).map { base.copy(id="b$it") }
        val bounded=boundedContext(many,AiLaunchContext(AiModule.KNOWLEDGE,"b2010"),null,mutableListOf())
        check(bounded.size==2000 && bounded.first().id=="b2010")
    }
    test("knowledge conflict beyond context limit excluded before slicing") {
        val first=base.copy(id="conflict")
        val many=(1..2005).map { base.copy(id="safe$it") }
        val notes=mutableListOf<String>()
        val r=boundedContext(listOf(first)+many+first.copy(body="incompatible"),AiLaunchContext(AiModule.KNOWLEDGE,first.id),null,notes)
        check(r.size==2000 && r.none{it.id==first.id} && notes.size==2)
    }
    test("identical article duplicates do not consume context budget") {
        val notes=mutableListOf<String>(); val r=boundedContext(listOf(base,base,otherArticle),AiLaunchContext(),null,notes)
        check(r==listOf(base,otherArticle) && notes.size==1)
    }
    test("057 structured mode without other context") { check(useLocalEvidence(null,AiMode.KNOWLEDGE,AiLaunchContext())) }
    test("057 pinned article local") { check(useLocalEvidence(AiModule.KNOWLEDGE,AiMode.LOCAL,startArticle)) }
    test("057 weather grounded") { check(useLocalEvidence(AiModule.WEATHER,AiMode.LOCAL,AiLaunchContext())) }
    test("057 other module keeps normal path") { check(!useLocalEvidence(AiModule.GEAR,AiMode.LOCAL,startArticle)) }
    val refs=listOf(base.citation(),placeRow.citation())
    test("058 cross-module IDs independent") { check(modelEvidence(evidenceCtx,refs,5)==listOf(base,placeRow)) }
    test("058 irrelevant leading records not cited") { check(modelEvidence(evidenceCtx,refs,1)==listOf(base)) }
    test("058 no baseline no records") { check(modelEvidence(evidenceCtx,emptyList(),5).isEmpty()) }
    test("058 order follows references") { check(modelEvidence(evidenceCtx,refs.reversed(),1)==listOf(placeRow)) }
    test("058 duplicates excluded") { check(modelEvidence(evidenceCtx,refs+refs,5).size==2) }
    test("058 disabled personal data blocks personal sources") { check(modelEvidence(evidenceCtx.copy(isPersonalDataEnabled=false),refs,5)==listOf(base)) }
    test("058 unread module suppressed") { check(modelEvidence(evidenceCtx.copy(usedModules=setOf(AiModule.MAP)),refs,5)==listOf(placeRow)) }
    test("058 ambiguous target excluded") { check(modelEvidence(evidenceCtx.copy(records=evidenceCtx.records+placeRow.copy(body="Конфликт")),refs,5)==listOf(base)) }
    test("058 withdrawn omitted") { check(modelEvidence(evidenceCtx.copy(records=listOf(base.copy(fields=mapOf("archived" to "true")))),refs,5).isEmpty()) }
    test("058 changed title omitted") { check(modelEvidence(evidenceCtx,listOf(base.citation().copy(title="Новое имя")),5).isEmpty()) }
    test("058 bounded excerpts") { check(modelExcerpt(base.copy(body="я".repeat(900))).length<=283) }
    test("058 invalid limit") { check(runCatching { modelEvidence(evidenceCtx,refs,0) }.isFailure) }
    test("future verification timestamp cannot support full metadata") { check(!AiKnowledgeEvidence.hasVerificationMetadata(base.copy(verifiedAt=101L),100L));check(AiKnowledgeEvidence.hasVerificationMetadata(base,100L)) }
    test("duplicate ordinary ID with different title is ambiguous") { check(modelEvidence(evidenceCtx.copy(records=evidenceCtx.records+placeRow.copy(title="Другая точка")),refs,5)==listOf(base)) }
    test("identical ordinary duplicates collapse") { check(modelEvidence(evidenceCtx.copy(records=evidenceCtx.records+placeRow),refs,5)==listOf(base,placeRow)) }
    test("journal distinct events can share outing ID") { val event=placeRow.copy(module=AiModule.JOURNAL,kind="event",fields=mapOf("eventId" to "e1"));val other=event.copy(title="Другое",fields=mapOf("eventId" to "e2")); val c=AiContextRead(listOf(event,other),emptyList(),setOf(AiModule.JOURNAL),true); check(modelEvidence(c,listOf(event.citation()),5)==listOf(event)) }
    test("journal conflicting event ID rejected despite different title") { val event=placeRow.copy(module=AiModule.JOURNAL,kind="event",fields=mapOf("eventId" to "e1"));val other=event.copy(title="Другое"); val c=AiContextRead(listOf(event,other),emptyList(),setOf(AiModule.JOURNAL),true); check(modelEvidence(c,listOf(event.citation()),5).isEmpty()) }
    test("journal conflicting outing ID rejected") { val row=placeRow.copy(module=AiModule.JOURNAL,kind="outing"); val c=AiContextRead(listOf(row,row.copy(title="Другое")),emptyList(),setOf(AiModule.JOURNAL),true);check(modelEvidence(c,listOf(row.citation()),5).isEmpty()) }
    // Deliberately inconsistent contexts simulate stale or incorrectly assembled snapshots.
    val privateOuting=AiLocalRecord(AiModule.JOURNAL,"private-outing","PRIVATE_OUTING_09","Запись","outing")
    val privateGear=AiLocalRecord(AiModule.GEAR,"private-gear","PRIVATE_GEAR_09","Снаряжение","item")
    val privatePlace=AiLocalRecord(AiModule.MAP,"private-place","PRIVATE_PLACE_09","Берег","place")
    val privateRows=listOf(privateOuting,privateGear,privatePlace)
    val privateModules=setOf(AiModule.JOURNAL,AiModule.GEAR,AiModule.MAP)
    val inconsistent=AiContextRead(privateRows+base,emptyList(),privateModules+AiModule.KNOWLEDGE,false)
    val unread=AiContextRead(privateRows+base,emptyList(),setOf(AiModule.KNOWLEDGE),true)
    fun noPrivate(a:AiAnswer) = a.sources.all { it.module==AiModule.KNOWLEDGE } && !a.text.contains("PRIVATE_")
    test("privacy off overrides stale module flags") { check(noPrivate(offlineEngine.answer("Покажи мои выезды",AiMode.DATA,AiLaunchContext(AiModule.JOURNAL),inconsistent))) }
    test("privacy off also constrains insights") { check(offlineEngine.insights(inconsistent).all(::noPrivate)) }
    test("unread modules excluded from insights") { check(offlineEngine.insights(unread).all(::noPrivate)) }
    test("unread modules excluded from generic dialogue fallback") { check(noPrivate(offlineEngine.answer("PRIVATE_GEAR_09",AiMode.LOCAL,AiLaunchContext(),unread))) }
    test("private rows excluded in direct dialogue even with malformed caller") { val a=AiDialogueEngine().processQuery("PRIVATE_GEAR_09",emptyList(),privateRows,false,AiMode.LOCAL); check(noPrivate(a)) }
    test("unread catalogue not used on refused module") { val c=AiContextRead(listOf(base),emptyList(),emptySet(),false); check(offlineEngine.answer("окунь",AiMode.GEAR,AiLaunchContext(),c).sources.isEmpty()) }
    test("permitted personal insights still available") { val c=inconsistent.copy(isPersonalDataEnabled=true); check(offlineEngine.insights(c).any { a -> a.sources.any { it.id==privateOuting.id } }) }
    val derivedMap=mapPlace.copy(fields=mapPlace.fields+mapOf("visitCount" to "987", "linkedOutingIds" to "private-outing", "rawLinkedOutingIds" to "private-outing", "lastVisit" to "123456", "outingKinds" to "PRIVATE_OUTING_09"))
    val derivedContext=AiContextRead(listOf(derivedMap,derivedMap.copy(id="second",fields=derivedMap.fields+ ("visitCount" to "2"))),emptyList(),setOf(AiModule.MAP),true)
    test("MAP linked journal counts excluded when JOURNAL unread") { check(offlineEngine.insights(derivedContext).none { it.insightKey=="map:linked-visits" || it.text.contains("987") }) }
    test("MAP derived journal metadata removed from snapshot") { check(derivedContext.authorizedSnapshot().records.all { row -> listOf("visitCount","linkedOutingIds","rawLinkedOutingIds","lastVisit","outingKinds").none { it in row.fields } }) }
    test("MAP authorized journal metadata retained") { check(derivedContext.copy(usedModules=setOf(AiModule.MAP,AiModule.JOURNAL)).authorizedSnapshot().records.first().fields["visitCount"]=="987") }
    test("privacy off suppresses private source warnings") { val c=inconsistent.copy(warnings=listOf("JOURNAL: PRIVATE_OUTING_09","KNOWLEDGE: synthetic warning")); val a=c.authorizedSnapshot();check(a.warnings==listOf("KNOWLEDGE: synthetic warning")) }
    val allPrivacy=AiPreferences(usePersonalData=true,enabledModules=AiModule.entries.toSet())
    val restrictedPrivacy=allPrivacy.copy(enabledModules=allPrivacy.enabledModules-AiModule.JOURNAL)
    val oldChat=AiConversation(id="synthetic",createdAt=1,updatedAt=4,context=AiLaunchContext(AiModule.JOURNAL,"private-outing"),messages=listOf(AiMessage(role=AiMessageRole.USER,text="Вопрос",createdAt=2),AiMessage(role=AiMessageRole.ASSISTANT,text="PRIVATE_OUTING_10",createdAt=5)))
    val oldSnapshot=AiSnapshot(listOf(oldChat),allPrivacy)
    test("permission revocation resets context without erasing history") { val c=conversationsAfterPermissionChange(oldSnapshot,restrictedPrivacy,3).single();check(c.messages==oldChat.messages && c.context==AiLaunchContext() && c.contextResetAt==6L && c.updatedAt==6L) }
    test("global switch revocation resets every conversation") { val c=conversationsAfterPermissionChange(oldSnapshot,allPrivacy.copy(usePersonalData=false),20).single();check(c.contextResetAt==20L && modelHistory(c,allPrivacy).isEmpty()) }
    test("permission expansion preserves context") { check(conversationsAfterPermissionChange(oldSnapshot.copy(preferences=restrictedPrivacy),allPrivacy,20)==listOf(oldChat)) }
    test("unrelated preference edit preserves context") { check(conversationsAfterPermissionChange(oldSnapshot,allPrivacy.copy(mode=AiMode.GEAR),20)==listOf(oldChat)) }
    test("legacy assistant history not sent under restricted permissions") { check(modelHistory(oldChat,restrictedPrivacy)==oldChat.messages.take(1));check(modelHistory(oldChat,AiPreferences())==oldChat.messages.take(1)) }
    test("full permission history respects explicit reset") { check(modelHistory(oldChat,allPrivacy)==oldChat.messages);check(modelHistory(oldChat.copy(contextResetAt=6),allPrivacy).isEmpty()) }
    test("provider permissions override stale producer flags") { val c=inconsistent.copy(isPersonalDataEnabled=true,warnings=listOf("JOURNAL: PRIVATE_OUTING_10","KNOWLEDGE: public"));val safe=c.restrictToPreferences(restrictedPrivacy);check(safe.records.none { it.module==AiModule.JOURNAL } && safe.warnings==listOf("KNOWLEDGE: public")) }
    test("provider master switch blocks private rows and diagnostics") { val c=inconsistent.copy(isPersonalDataEnabled=true,warnings=listOf("GEAR: PRIVATE_GEAR_10","KNOWLEDGE: public"));val safe=c.restrictToPreferences(allPrivacy.copy(usePersonalData=false));check(safe.records==listOf(base) && safe.warnings==listOf("KNOWLEDGE: public") && !safe.isPersonalDataEnabled) }
    test("model evidence removes unauthorized journal-derived MAP fields") { val evidence=modelEvidence(derivedContext,listOf(derivedMap.citation()),5).single();check("visitCount" !in evidence.fields && "linkedOutingIds" !in evidence.fields) }
    println("$passed scenarios passed, $failed failed"); check(failed==0)
}

private fun checkAiMetadataParity() {
    // Predicate from version 014, kept here as the regression oracle.
    fun old(row: AiLocalRecord, nowMillis: Long): Boolean =
        row.module == AiModule.KNOWLEDGE && row.fields["status"] == KnowledgeSourceStatus.VERIFIED.label &&
            (row.verifiedAt ?: 0L) in 1L..nowMillis && !row.sourceTitle.isNullOrBlank() &&
            isSafeKnowledgeSource(row.sourceUrl) && row.body.isNotBlank()
    val statuses = KnowledgeSourceStatus.entries.map { it.label } + listOf(null, "VERIFIED", "")
    val dates = listOf(null, -1L, 0L, 1L, 100L, 101L, Long.MAX_VALUE)
    val titles = listOf(null, "", "  ", "source")
    val urls = listOf(null, "", "https://example.org", "https://example.org:443/a", "http://example.org", "https://user@example.org", "https://example.org:80", "https://example.org/a b", "https:opaque", "https://example.org/" + "a".repeat(4096))
    var count = 0
    var accepted = 0
    for (module in AiModule.entries) for (status in statuses) for (date in dates) for (title in titles) for (url in urls) for (body in listOf("", " ", "text")) for (now in listOf(0L,100L,Long.MAX_VALUE)) {
        val row = AiLocalRecord(module,"a","article",body,"article",fields=status?.let { mapOf("status" to it) }.orEmpty(), verifiedAt=date,sourceTitle=title,sourceUrl=url)
        val expected = old(row,now)
        check(AiKnowledgeEvidence.hasVerificationMetadata(row,now) == expected) { "mismatch $module $status $date $title $url $body $now" }
        if (expected) accepted++
        count++
    }
    check(accepted > 0)
    println("AI_METADATA_PARITY=$count; ACCEPTED=$accepted; MISMATCHES=0")
}
