package dalveter.intelligence

/** Bounded, opt-in conversational context; no raw messages or location history. */
data class DialoguePolicy(val rememberResults: Boolean = false, val ttlSeconds: Long = 600, val preferences: AssistantPreferences = AssistantPreferences()) {
    init { require(ttlSeconds in 30..3600) }
    val resultLimit: Int get() = if (preferences.compact) minOf(2, preferences.resultLimit) else preferences.resultLimit
}
enum class DialogueState { ANSWER, ARTICLE, RESULTS, NO_CONTEXT, NO_SUCH_RESULT, RESET }
data class DialogueReply(val state: DialogueState, val message: String, val intent: Intent? = null, val references: List<CatalogHit> = emptyList(), val modelState: ModelState? = null, val selectedNumber: Int? = null)
private data class ResultRef(val id: String, val revision: Long, val score: Int)
private data class ResultContext(val createdAt: Long, val refs: List<ResultRef>, val selected: Int? = null)

/** Single-owner session: call sequentially off UI thread. Catalog is immutable for session lifetime.
 * Create a new session when replacing catalog, account or expedition. No network or persistence. */
class Dialogue(private val catalog: EncyclopediaCatalog, private val ranker: LocalRanker? = null, policy: DialoguePolicy = DialoguePolicy()) {
    private var policy = policy
    private var context: ResultContext? = null
    private var lastTime: Long? = null
    private val assistant = GroundedAssistant(catalog, ranker)
    fun configure(next: DialoguePolicy) {
        if (next != policy) context = null
        policy = next
    }
    fun reset() { context = null; lastTime = null }
    fun retainedCount(): Int = context?.refs?.size ?: 0
    private fun noContext() = DialogueReply(DialogueState.NO_CONTEXT,"Нет сохранённых результатов текущего сеанса. Выполните новый поиск.")
    private fun hit(ref: ResultRef, now: Long, maxAgeSeconds: Long): CatalogHit? {
        val record = catalog.article(ref.id)?.takeIf { it.revision == ref.revision } ?: return null
        val freshness = if (record.source == null || record.reviewedEpochSeconds == null) Freshness.UNKNOWN else Observation(Unit,"catalog",record.reviewedEpochSeconds).freshness(now,maxAgeSeconds)
        return CatalogHit(record,ref.score,freshness)
    }
    fun answer(query: String, now: Long, maxAgeSeconds: Long, modelPolicy: ModelPolicy = ModelPolicy()): DialogueReply {
        require(now in 0..253402300799L && maxAgeSeconds in 0..253402300799L)
        // Clock rollback invalidates prior context; the current query still goes through guards.
        if (lastTime?.let { now < it } == true || context?.let { now - it.createdAt >= policy.ttlSeconds } == true) context = null
        lastTime = now
        val command = if (query.length <= 128) query.trim().lowercase(java.util.Locale.ROOT).replace('ё','е').replace(Regex("\\s+")," ") else ""
        if (command in setOf("сбросить диалог","очистить диалог")) { context = null; return DialogueReply(DialogueState.RESET,"Контекст текущего сеанса очищен.") }
        val numbered = Regex("(?:открой|покажи) (?:статью|результат) ([0-9]{1,3})").matchEntire(command)
        val list = command in setOf("покажи результаты","список результатов")
        val relative = command in setOf("следующая статья","предыдущая статья","повтори статью")
        if (numbered != null || list || relative) {
            val c = context ?: return noContext()
            val hits = c.refs.map { hit(it,now,maxAgeSeconds) ?: run { context = null; return noContext() } }
            if (list) return DialogueReply(DialogueState.RESULTS,"Результаты текущего сеанса; актуальность пересчитана.", Intent.KNOWLEDGE,hits)
            val number = numbered?.groupValues?.get(1)?.toInt() ?: when(command) {
                "следующая статья" -> (c.selected ?: 0) + 1
                "предыдущая статья" -> (c.selected ?: 1) - 1
                else -> c.selected ?: 0
            }
            if (number !in 1..hits.size) return DialogueReply(DialogueState.NO_SUCH_RESULT,"Укажите номер от 1 до ${hits.size}.")
            context = c.copy(selected = number)
            return DialogueReply(DialogueState.ARTICLE,"Выдержка из справочника; проверьте источник и актуальность.",Intent.KNOWLEDGE,listOf(hits[number-1]),selectedNumber=number)
        }
        // Any independent question, including an emergency or sensitive request, clears old context first.
        context = null
        val result = assistant.answer(query,now,maxAgeSeconds,modelPolicy,policy.resultLimit)
        if (policy.rememberResults && result.baseline.intent == Intent.KNOWLEDGE && result.references.isNotEmpty()) {
            context = ResultContext(now,result.references.map { ResultRef(it.record.article.id,it.record.revision,it.score) })
        }
        return DialogueReply(DialogueState.ANSWER,result.displayMessage,result.baseline.intent,result.references,result.modelState)
    }
}

/** Explicit caller-supplied snapshot; no automatic reads, caching, commands or notifications. */
data class ReviewInput(val context: ContextSnapshot, val roster: DeviceRoster, val telemetry: TelemetryBatch, val observedAt: Long?) {
    init { require(observedAt == null || observedAt in 0..253402300799L) }
}
enum class ReviewScope { ALL, ROUTE, EQUIPMENT, EXPEDITION, SOURCES }
enum class SnapshotState { MISSING, UNKNOWN_TIME, FUTURE, STALE, CURRENT }
data class ReviewPage(val state: SnapshotState, val scope: ReviewScope, val notices: List<ReviewNotice>, val total: Int, val checkNowTotal: Int, val verifyTotal: Int, val omitted: Int, val message: String)
object DialogueReview {
    fun review(input: ReviewInput?, now: Long, maxSnapshotAge: Long = 60, scope: ReviewScope = ReviewScope.ALL, limit: Int = 20, profile: PlanningProfile = PlanningProfile(), geoPolicy: GeoPolicy = GeoPolicy(), trackingPolicy: TrackingPolicy = TrackingPolicy()): ReviewPage {
        require(now in 0..253402300799L && maxSnapshotAge in 0..3600 && limit in 1..100)
        fun empty(state: SnapshotState) = ReviewPage(state,scope,emptyList(),0,0,0,0,"Актуальный снимок не подтверждён. Запросите данные заново; отсутствие предупреждений не означает безопасность.")
        if(input == null) return empty(SnapshotState.MISSING)
        val timestamp = input.observedAt ?: return empty(SnapshotState.UNKNOWN_TIME)
        if(timestamp > now) return empty(SnapshotState.FUTURE)
        if(now - timestamp > maxSnapshotAge) return empty(SnapshotState.STALE)
        val connected = ConnectedContextAdvisor.review(input.context,input.roster,input.telemetry,now,profile,geoPolicy,trackingPolicy)
        val selected = when(scope) {
            ReviewScope.ALL -> connected.notices
            ReviewScope.ROUTE -> listOf(GeoAdvisor.notice(connected.context.geo))
            ReviewScope.EQUIPMENT -> connected.context.notices.filter { it.key.startsWith("equipment:") } + connected.tracking.notices
            ReviewScope.EXPEDITION -> connected.context.notices.filter { it.key.startsWith("expedition:") }
            ReviewScope.SOURCES -> connected.notices.filter { it.key.startsWith("feed:") }
        }.sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key})
        return ReviewPage(SnapshotState.CURRENT,scope,selected.take(limit),selected.size,selected.count { it.priority == ReviewPriority.CHECK_NOW },selected.count { it.priority == ReviewPriority.VERIFY },(selected.size-limit).coerceAtLeast(0),"Сводка по переданному снимку. Актуальность отдельных измерений оценивается отдельно; безопасность не подтверждается.")
    }
}
