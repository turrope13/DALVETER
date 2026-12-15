package dalveter.intelligence

fun releaseChecks(): Int {
    var count = 0
    fun v(name: String, ok: Boolean) { check(ok) { "release $name" }; count++; println("PASS release $name") }
    val catalog = EncyclopediaCatalog(listOf(CatalogRecord(Article("a", "Компас", "Описание компаса"), "Тест", 100, 1)))
    val settings = IntegrationSettings(dialogue = DialoguePolicy(true,60), catalogMaxAge = 30, maxSnapshotAge = 20)
    val runtime = IntelligenceRelease.open(catalog, settings = settings)
    fun ask(q: String, now: Long = 110): AnswerCard {
        check(runtime.execute(runtime.begin(AssistantAction.Ask(q))!!, now) == ExecutionStatus.DELIVERED)
        return ((runtime.state(now) as ScreenState.Ready).result as ScreenResult.Answer).card
    }
    v("version", IntelligenceRelease.VERSION == "1.0.0" && IntelligenceRelease.CONTRACT_VERSION == 1)
    v("default opt-in", !IntegrationSettings().dialogue.rememberResults && !IntegrationSettings().model.enabled)
    v("invalid age", runCatching { IntegrationSettings(maxSnapshotAge = -1) }.isFailure)
    v("invalid catalog age", runCatching { IntegrationSettings(catalogMaxAge = -1) }.isFailure)
    v("invalid limit", runCatching { IntegrationSettings(noticeLimit = 101) }.isFailure)
    v("idle", runtime.state(110) == ScreenState.Idle)
    v("knowledge", ask("компас").articles.single().id == "a")
    v("source retained", ask("покажи результаты").articles.single().source == "Тест")
    v("model disabled", ask("компас").modelState == ModelState.DISABLED)
    runtime.clear(); runtime.flushPendingReset()
    v("flush no new request", runtime.state(110) == ScreenState.Idle)
    v("context cleared", ask("покажи результаты").state == DialogueState.NO_CONTEXT)
    v("emergency bypass", ask("SOS").urgent)
    val input = ReviewInput(ContextSnapshot(), DeviceRoster(emptyList()), TelemetryBatch(emptyList(),emptyList()),100)
    fun review(now: Long, snapshot: ReviewInput? = input): RecommendationCard {
        check(runtime.execute(runtime.begin(QuickAction.OVERVIEW)!!, now, snapshot) == ExecutionStatus.DELIVERED)
        return ((runtime.state(now) as ScreenState.Ready).result as ScreenResult.Review).card
    }
    v("current review", review(110).state == SnapshotState.CURRENT)
    v("valid exact boundary", runtime.state(120) is ScreenState.Ready)
    v("expired snapshot discarded", runtime.state(121) == ScreenState.Idle)
    v("rollback cannot revive", runtime.state(110) == ScreenState.Idle)
    v("stale snapshot no counts", review(121).counts == null)
    v("missing snapshot no counts", review(121,null).counts == null)
    v("future snapshot no counts", review(99).counts == null)
    v("unknown snapshot no counts", review(110,input.copy(observedAt=null)).counts == null)
    v("new snapshot", review(110,input.copy(observedAt=110)).state == SnapshotState.CURRENT)
    v("display age boundary", runtime.state(125) is ScreenState.Ready)
    v("display max age", runtime.state(126) == ScreenState.Idle)
    review(110,input.copy(observedAt=110)); v("clock rollback invalidates",runtime.state(109)==ScreenState.Idle)
    review(110); v("new question replaces expiry", ask("компас",111).articles.size==1 && runtime.state(999) is ScreenState.Ready)
    val old = runtime.begin(QuickAction.ROUTE)!!
    val next = runtime.begin(QuickAction.CHECKLIST)!!
    v("old task superseded",runtime.execute(old,110,input)==ExecutionStatus.SUPERSEDED)
    v("checklist delivered",runtime.execute(next,110)==ExecutionStatus.DELIVERED)
    val pending = runtime.begin(QuickAction.OVERVIEW)!!
    runtime.close(); runtime.flushPendingReset(); runtime.cleanup()
    v("close visible", runtime.state(110)==ScreenState.Closed)
    v("closed no task", runtime.begin(QuickAction.OVERVIEW)==null)
    v("pending closed", runtime.execute(pending,110,input)==ExecutionStatus.SUPERSEDED)
    val independent = IntelligenceRelease.open(catalog)
    v("independent runtime", independent.state(110)==ScreenState.Idle)
    independent.close(); independent.cleanup()
    val dialogue = Dialogue(catalog,policy=DialoguePolicy(true,60))
    val execution = AssistantExecution(AssistantScreenWorker(dialogue))
    execution.execute(execution.begin(AssistantAction.Ask("компас"))!!,110,30)
    v("retained before clear", dialogue.retainedCount()==1)
    execution.clear(); execution.flushPendingReset()
    v("actual reset without request", dialogue.retainedCount()==0)
    execution.flushPendingReset(); v("flush idempotent", dialogue.retainedCount()==0)
    execution.close(); execution.cleanup()
    return count
}
