package dalveter.ai.engine

data class RuntimeLimits(val contextTokens: Int = 2048, val timeoutMs: Long = 120_000, val threads: Int = 2) {
    init { require(contextTokens in 128..32768 && timeoutMs in 1..600_000 && threads in 1..16) }
}
/** Cooperative monotonic deadline; a hung native call needs process isolation. */
class RunBudget(private val cancellation: Cancellation, timeoutMs: Long, private val nanoTime: () -> Long = System::nanoTime) {
    init { require(timeoutMs in 1..600_000) }
    private val start = nanoTime()
    private val duration = timeoutMs * 1_000_000L
    fun reason(): ErrorCode? = when {
        cancellation.isCancelled -> ErrorCode.CANCELLED
        nanoTime() - start >= duration -> ErrorCode.TIMEOUT
        else -> null
    }
    fun stopRequested() = reason() != null
    fun check() { reason()?.let { throw BackendFailure(it) } }
}
/** The host must verify integrity and supply an immutable private file lease. */
interface ModelLease : AutoCloseable { val path: String }
fun interface ModelFiles { fun acquire(artifact: Artifact, budget: RunBudget): ModelLease }
/** prepare applies the actual chat template and counts all input tokens, including special tokens/media. */
interface RuntimeSession : AutoCloseable {
    val contextCapacity: Int
    fun prepare(request: GenerationRequest, budget: RunBudget): Int
    /** Synchronous worker call; maxTokens is a hard provider limit; no late callbacks. */
    fun generate(maxTokens: Int, budget: RunBudget, emit: (String) -> Unit): Int
}
interface RuntimeProvider {
    val kind: Backend
    fun supports(artifact: Artifact): Boolean
    fun open(lease: ModelLease, artifact: Artifact, limits: RuntimeLimits, budget: RunBudget): RuntimeSession
}
class SessionBackend(private val provider: RuntimeProvider, private val files: ModelFiles,
    private val limits: RuntimeLimits = RuntimeLimits(), private val nanoTime: () -> Long = System::nanoTime) : LocalBackend {
    override val kind get() = provider.kind
    override fun generate(artifact: Artifact, request: GenerationRequest, cancellation: Cancellation, emit: (String) -> Unit) {
        val budget = RunBudget(cancellation, limits.timeoutMs, nanoTime)
        budget.check()
        if (!canRun(artifact, request)) throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
        files.acquire(artifact,budget).use { lease ->
            budget.check()
            provider.open(lease,artifact,limits,budget).use { session ->
                budget.check()
                val capacity = minOf(session.contextCapacity,limits.contextTokens)
                if (capacity <= 0) throw BackendFailure(ErrorCode.ENGINE_FAILURE)
                val input = session.prepare(request,budget)
                budget.check()
                if (input <= 0 || input > capacity - request.maxOutputTokens) throw BackendFailure(ErrorCode.CONTEXT_LIMIT)
                val active = java.util.concurrent.atomic.AtomicBoolean(true)
                var chars = 0
                val owner = Thread.currentThread()
                val tokens = try { session.generate(request.maxOutputTokens,budget) { chunk ->
                    if (Thread.currentThread() !== owner || !active.get()) throw BackendFailure(ErrorCode.ENGINE_FAILURE)
                    budget.check()
                    if (chunk.length > 65_536 - chars) throw BackendFailure(ErrorCode.ENGINE_FAILURE)
                    chars += chunk.length
                    if (chunk.isNotEmpty()) emit(chunk)
                } } finally { active.set(false) }
                budget.check()
                if (tokens !in 1..request.maxOutputTokens || chars == 0) throw BackendFailure(ErrorCode.ENGINE_FAILURE)
            }
        }
        budget.check()
    }

    private fun canRun(artifact: Artifact, request: GenerationRequest): Boolean =
        artifact.backend == kind && request.capability in artifact.capabilities && provider.supports(artifact)
}
