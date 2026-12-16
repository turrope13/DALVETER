package dalveter.ai.engine

enum class ChatPhase { IDLE, QUEUED, RUNNING, COMPLETE, NO_DATA, FAILED, CANCELLED }
data class ChatState(val history: ChatHistory, val phase: ChatPhase, val partial: String = "", val error: ErrorCode? = null, val retrievedSources: List<RagEvidence> = emptyList())
/** Opaque in-process job; do not persist or send over IPC. */
class ChatJob internal constructor(internal val request: GenerationRequest, internal val question: String, internal val cancellation: Cancellation = Cancellation())

/** One worker job per controller. No disk IO or model callbacks under the state lock. */
class ChatController(private val engine: ChatEngine, private val knowledge: KnowledgeLookup = KnowledgeLookup { _, _ -> null },
    private val prompts: ChatPrompt = ChatPrompt(), initial: ChatHistory = ChatHistory(), private val grounding: KnowledgeGrounding? = null) {
    private var state = ChatState(initial.detached(), ChatPhase.IDLE)
    private var active: ChatJob? = null
    private var worker: ChatJob? = null
    @Synchronized fun snapshot(): ChatState = state.copy(history=state.history.detached(), retrievedSources=state.retrievedSources.toList())
    @Synchronized fun begin(question: String, mode: Mode = Mode.AUTO, customId: String? = null): ChatJob? = enqueue(question, mode, customId, false)
    @Synchronized fun retry(mode: Mode = Mode.AUTO, customId: String? = null): ChatJob? {
        val last = state.history.turns.lastOrNull()
        val retryable = state.phase in setOf(ChatPhase.COMPLETE,ChatPhase.FAILED,ChatPhase.NO_DATA,ChatPhase.CANCELLED,ChatPhase.IDLE)
        return if (retryable && last != null) enqueue(last.question, mode, customId, true) else null
    }
    private fun enqueue(question: String, mode: Mode, customId: String?, replace: Boolean): ChatJob? {
        if (active != null || worker != null || question.isBlank() || question.length > 4096) return null
        if (mode == Mode.CUSTOM && (customId == null || !customId.matches(Regex("[A-Za-z0-9._-]{1,100}")))) return null
        val past = if (replace) state.history.turns.dropLast(1) else state.history.turns
        val prompt = prompts.build(past, question) ?: return null
        val job = ChatJob(GenerationRequest(prompt,mode,customId),question)
        active = job
        state = ChatState(state.history.copy(turns=(past + ChatTurn(question)).takeLast(24)), ChatPhase.QUEUED)
        return job
    }
    @Synchronized fun cancel(): Boolean {
        val job = active ?: return false
        job.cancellation.cancel(); active = null
        state = state.copy(phase=ChatPhase.CANCELLED,partial="",error=ErrorCode.CANCELLED,retrievedSources=emptyList())
        return true
    }
    @Synchronized fun clear() {
        active?.cancellation?.cancel(); active = null
        state = ChatState(ChatHistory(),ChatPhase.IDLE)
    }
    @Synchronized private fun claim(job: ChatJob): Boolean {
        if (active !== job || worker != null) return false
        worker = job; state = state.copy(phase=ChatPhase.RUNNING); return true
    }
    @Synchronized private fun delta(job: ChatJob, value: String) {
        if (active === job && !job.cancellation.isCancelled) state = state.copy(partial=value)
    }
    @Synchronized private fun finish(job: ChatJob, answer: ChatAnswer?, phase: ChatPhase, error: ErrorCode? = null) {
        if (active !== job || job.cancellation.isCancelled) return
        val turns = state.history.turns
        state = ChatState(state.history.copy(turns=turns.dropLast(1) + turns.last().copy(answer=answer)),phase,error=error,retrievedSources=if(answer?.origin==AnswerOrigin.MODEL) state.retrievedSources else emptyList())
        active = null
    }
    @Synchronized private fun release(job: ChatJob) { if (worker === job) worker = null }
    @Synchronized private fun recordEvidence(job: ChatJob, evidence: List<RagEvidence>) {
        if(active === job && !job.cancellation.isCancelled) state=state.copy(retrievedSources=evidence.toList())
    }
    /** Execute on a dedicated host worker. Cancelling suppresses old output but cannot kill a hung native call. */
    fun execute(job: ChatJob): Boolean {
        if (!claim(job)) return false
        try {
            val buf = StringBuilder(); var terminal: EngineEvent? = null
            val owner = Thread.currentThread(); val invalid = java.util.concurrent.atomic.AtomicBoolean(false)
            val open = java.util.concurrent.atomic.AtomicBoolean(true)
            val rag = grounding?.augment(job.question,job.request.prompt,job.cancellation)
            if(job.cancellation.isCancelled) return true
            val request = if(rag!=null) { recordEvidence(job,rag.evidence); job.request.copy(prompt=rag.prompt) } else job.request
            try {
                engine.run(request,job.cancellation) { event ->
                    if (Thread.currentThread() !== owner || !open.get()) { invalid.set(true); return@run }
                    if (job.cancellation.isCancelled) return@run
                    if (terminal != null) { invalid.set(true); return@run }
                    when (event) {
                        is EngineEvent.Delta -> {
                            if (event.text.length > 65536 - buf.length) invalid.set(true)
                            else if (!invalid.get()) { buf.append(event.text); delta(job,buf.toString()) }
                        }
                        else -> terminal = event
                    }
                }
            } finally { open.set(false) }
            if (job.cancellation.isCancelled) return true
            if (invalid.get()) { finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE); return true }
            when (val t = terminal) {
                is EngineEvent.Finished -> {
                    if (buf.isBlank()) finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE)
                    else finish(job,ChatAnswer(buf.toString(),AnswerOrigin.MODEL,t.modelId),ChatPhase.COMPLETE)
                }
                is EngineEvent.KnowledgeFallback -> {
                    if (buf.isNotEmpty()) finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE)
                    else {
                        val answer = knowledge.find(job.question,job.cancellation)
                        if (answer == null) finish(job,null,ChatPhase.NO_DATA)
                        else if (answer.origin != AnswerOrigin.KNOWLEDGE) finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE)
                        else finish(job,answer.copy(sources=answer.sources.toList()),ChatPhase.COMPLETE)
                    }
                }
                is EngineEvent.Failed -> finish(job,null,if(t.code==ErrorCode.CANCELLED) ChatPhase.CANCELLED else ChatPhase.FAILED,t.code)
                else -> finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE)
            }
        } catch (_: Exception) { finish(job,null,ChatPhase.FAILED,ErrorCode.ENGINE_FAILURE) }
        finally { release(job) }
        return true
    }
}
