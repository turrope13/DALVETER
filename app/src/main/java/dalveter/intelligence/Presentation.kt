package dalveter.intelligence

/** Framework-neutral UI contract; no Android classes, network, or side effects. */
enum class QuickAction(val label: String, val scope: ReviewScope? = null, val query: String? = null) {
    OVERVIEW("Сводка экспедиции", ReviewScope.ALL), ROUTE("Маршрут", ReviewScope.ROUTE),
    EQUIPMENT("Оборудование", ReviewScope.EQUIPMENT), EXPEDITION("Ресурсы экспедиции", ReviewScope.EXPEDITION),
    SOURCES("Источники данных", ReviewScope.SOURCES), CHECKLIST("Снаряжение", query = "чек-лист снаряжения"),
    CLEAR_DIALOGUE("Очистить диалог", query = "очистить диалог")
}
sealed class AssistantAction {
    data class Ask(val query: String) : AssistantAction()
    data class Review(val scope: ReviewScope) : AssistantAction()
    companion object {
        fun from(action: QuickAction): AssistantAction = action.scope?.let { Review(it) } ?: Ask(requireNotNull(action.query))
    }
}
data class ArticleCard(val id: String, val revision: Long, val title: String, val excerpt: String,
                       val source: String?, val reviewedAt: Long?, val freshness: Freshness, val freshnessLabel: String)
data class AnswerCard(val state: DialogueState, val intent: Intent?, val message: String,
                      val articles: List<ArticleCard>, val modelState: ModelState?, val selectedNumber: Int?, val urgent: Boolean)
data class NoticeCard(val key: String, val priority: ReviewPriority, val label: String, val message: String)
data class ReviewCounts(val total: Int, val checkNow: Int, val verify: Int, val omitted: Int)
data class RecommendationCard(val state: SnapshotState, val scope: ReviewScope, val statusLabel: String,
                              val message: String, val notices: List<NoticeCard>, val counts: ReviewCounts?)
object AssistantPresentation {
    fun freshnessLabel(value: Freshness): String = when(value) {
        Freshness.FRESH -> "Дата проверки актуальна"; Freshness.STALE -> "Дата проверки устарела"
        Freshness.UNKNOWN -> "Актуальность не подтверждена"; Freshness.FUTURE -> "Дата проверки в будущем"
    }
    fun snapshotLabel(value: SnapshotState): String = when(value) {
        SnapshotState.MISSING -> "Нет снимка"; SnapshotState.UNKNOWN_TIME -> "Время снимка неизвестно"
        SnapshotState.FUTURE -> "Снимок датирован будущим"; SnapshotState.STALE -> "Снимок устарел"
        SnapshotState.CURRENT -> "Снимок актуален; безопасность не подтверждена"
    }
    fun priorityLabel(value: ReviewPriority): String = when(value) {
        ReviewPriority.CHECK_NOW -> "Проверить сейчас"; ReviewPriority.VERIFY -> "Уточнить"; ReviewPriority.INFORMATION -> "Информация"
    }
    fun answer(reply: DialogueReply): AnswerCard {
        val urgent = reply.intent == Intent.EMERGENCY
        val articles = if (urgent) emptyList() else reply.references.map { hit ->
            val r = hit.record
            ArticleCard(r.article.id,r.revision,r.article.title,r.article.excerpt,r.source,r.reviewedEpochSeconds,hit.freshness,freshnessLabel(hit.freshness))
        }
        return AnswerCard(reply.state,reply.intent,reply.message,java.util.Collections.unmodifiableList(articles),if (urgent) null else reply.modelState,
            if (urgent) null else reply.selectedNumber,urgent)
    }
    fun review(page: ReviewPage): RecommendationCard {
        val current = page.state == SnapshotState.CURRENT
        val notices = if (current) page.notices.sortedWith(compareBy<ReviewNotice>{it.priority.ordinal}.thenBy{it.key})
            .map { NoticeCard(it.key,it.priority,priorityLabel(it.priority),it.message) } else emptyList()
        val counts = if (current) ReviewCounts(page.total,page.checkNowTotal,page.verifyTotal,page.omitted) else null
        return RecommendationCard(page.state,page.scope,snapshotLabel(page.state),page.message,java.util.Collections.unmodifiableList(notices),counts)
    }
}
/** Host calls on a serial worker and supplies a new snapshot for every review. */
class AssistantScreenWorker(private val dialogue: Dialogue) {
    fun run(action: AssistantAction, now: Long, catalogMaxAge: Long, input: ReviewInput? = null,
            modelPolicy: ModelPolicy = ModelPolicy(), maxSnapshotAge: Long = 60, limit: Int = 20,
            profile: PlanningProfile = PlanningProfile(), geoPolicy: GeoPolicy = GeoPolicy(), trackingPolicy: TrackingPolicy = TrackingPolicy()): ScreenResult = when(action) {
        is AssistantAction.Ask -> ScreenResult.Answer(AssistantPresentation.answer(dialogue.answer(action.query,now,catalogMaxAge,modelPolicy)))
        is AssistantAction.Review -> ScreenResult.Review(AssistantPresentation.review(DialogueReview.review(input,now,maxSnapshotAge,action.scope,limit,profile,geoPolicy,trackingPolicy)))
    }
    fun reset() = dialogue.reset()
}
sealed class ScreenResult {
    data class Answer(val card: AnswerCard): ScreenResult()
    data class Review(val card: RecommendationCard): ScreenResult()
}
sealed class ScreenState {
    object Idle: ScreenState()
    object Closed: ScreenState()
    data class Loading(val kind: RequestKind): ScreenState()
    data class Ready(val result: ScreenResult): ScreenState()
    data class Failed(val message: String): ScreenState()
}
enum class RequestKind { ANSWER, REVIEW }
/** Tokens contain no query, coordinate, or article reference; identity is unique across screens. */
class ScreenTicket internal constructor(internal val kind: RequestKind, internal val scope: ReviewScope?)
/** Thread-safe delivery gate. No worker execution, cancellation, timer, observer or persistent state.
 * Closing drops rendered state; host must separately reset the worker and cancel jobs. */
class AssistantScreenGate {
    private var current: ScreenTicket? = null
    private var screen: ScreenState = ScreenState.Idle
    @Synchronized fun state(): ScreenState = screen
    @Synchronized fun begin(action: AssistantAction): ScreenTicket? {
        if (screen == ScreenState.Closed) return null
        val scope = (action as? AssistantAction.Review)?.scope
        val kind = if(scope == null) RequestKind.ANSWER else RequestKind.REVIEW
        return ScreenTicket(kind,scope).also { current = it; screen = ScreenState.Loading(kind) }
    }
    @Synchronized fun complete(ticket: ScreenTicket, result: ScreenResult): Boolean {
        if (current !== ticket) return false
        val compatible = when(result) {
            is ScreenResult.Answer -> ticket.kind == RequestKind.ANSWER
            is ScreenResult.Review -> ticket.kind == RequestKind.REVIEW && ticket.scope == result.card.scope
        }
        if(!compatible) return false
        current = null; screen = ScreenState.Ready(result); return true
    }
    @Synchronized fun fail(ticket: ScreenTicket): Boolean {
        if(current !== ticket) return false
        current = null; screen = ScreenState.Failed("Не удалось получить результат. Повторите запрос."); return true
    }
    @Synchronized fun clear() { current = null; if(screen != ScreenState.Closed) screen = ScreenState.Idle }
    @Synchronized fun close() { current = null; screen = ScreenState.Closed }
}
