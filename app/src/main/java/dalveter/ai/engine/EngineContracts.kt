package dalveter.ai.engine

import java.util.concurrent.atomic.AtomicBoolean

enum class ErrorCode { CANCELLED, BUSY, NO_MODEL, BACKEND_UNAVAILABLE, INVALID_INPUT, RESOURCE_LIMIT, ENGINE_FAILURE, TIMEOUT, CONTEXT_LIMIT, MODEL_INVALID }
class BackendFailure(val code: ErrorCode) : Exception(code.name)
class Cancellation {
    private val cancelled = AtomicBoolean(false)
    fun cancel() { cancelled.set(true) }
    val isCancelled get() = cancelled.get()
}
/** References must be resolved only by a private, local, permission-aware host adapter. */
data class MediaRef(val localId: String, val kind: Capability) {
    init { require(kind != Capability.TEXT && localId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) }
}
data class GenerationRequest(val prompt: String, val mode: Mode = Mode.AUTO, val customId: String? = null,
    val media: MediaRef? = null, val maxOutputTokens: Int = 256) {
    init { require(prompt.isNotBlank() && prompt.length <= 16_384); require(maxOutputTokens in 1..1024) }
    val capability get() = media?.kind ?: Capability.TEXT
}
sealed interface EngineEvent {
    data class Delta(val text: String): EngineEvent
    data class Finished(val modelId: String): EngineEvent
    data class Failed(val code: ErrorCode): EngineEvent
    data class KnowledgeFallback(val reason: String): EngineEvent
}
/** Synchronous worker-only API. Backends must not use a network or retain input. */
interface LocalBackend {
    val kind: Backend
    fun generate(artifact: Artifact, request: GenerationRequest, cancellation: Cancellation, emit: (String) -> Unit)
}
/** One active generation per coordinator. Callbacks synchronous and nonthrowing; no raw exception disclosure. */
class EngineCoordinator(private val catalog: VerifiedCatalog, backends: List<LocalBackend>,
    private val device: () -> Device, private val evidence: () -> Map<String,Evidence>) {
    private val adapters = backends.associateBy { it.kind }
    private val busy = AtomicBoolean(false)
    init { require(adapters.size == backends.size) }
    fun run(request: GenerationRequest, cancellation: Cancellation, emit: (EngineEvent) -> Unit) {
        if (cancellation.isCancelled) { emit(EngineEvent.Failed(ErrorCode.CANCELLED)); return }
        if (!busy.compareAndSet(false,true)) { emit(EngineEvent.Failed(ErrorCode.BUSY)); return }
        var terminal: EngineEvent = EngineEvent.Failed(ErrorCode.ENGINE_FAILURE)
        try {
            val snapshot = evidence()
            val models = catalog.models(snapshot).filter { catalog.artifact(it.id)?.backend in adapters.keys }
            val route = ModelRouter(models).select(Request(request.capability, request.mode, request.customId),device())
            terminal = when (route) {
                is Route.KnowledgeOnly -> EngineEvent.KnowledgeFallback(route.reason)
                is Route.Unavailable -> EngineEvent.Failed(ErrorCode.NO_MODEL)
                is Route.Local -> {
                    val artifact = checkNotNull(catalog.artifact(route.modelId))
                    val fresh = catalog.models(evidence()).first { it.id == route.modelId }
                    val recheck = ModelRouter(listOf(fresh)).select(Request(request.capability,request.mode,request.customId),device())
                    if (recheck !is Route.Local) EngineEvent.Failed(ErrorCode.RESOURCE_LIMIT)
                    else if (cancellation.isCancelled) EngineEvent.Failed(ErrorCode.CANCELLED)
                    else {
                        var chars = 0
                        adapters.getValue(artifact.backend).generate(artifact,request,cancellation) { delta ->
                            if (cancellation.isCancelled) throw InterruptedException()
                            require(delta.length <= 65_536 - chars)
                            chars += delta.length
                            if (delta.isNotEmpty()) emit(EngineEvent.Delta(delta))
                        }
                        if (cancellation.isCancelled) EngineEvent.Failed(ErrorCode.CANCELLED)
                        else if (chars == 0) EngineEvent.Failed(ErrorCode.ENGINE_FAILURE)
                        else EngineEvent.Finished(artifact.modelId)
                    }
                }
            }
        } catch (failure: BackendFailure) {
            terminal = EngineEvent.Failed(failure.code)
        } catch (_: Exception) {
            terminal = EngineEvent.Failed(if(cancellation.isCancelled) ErrorCode.CANCELLED else ErrorCode.ENGINE_FAILURE)
        } finally {
            try { emit(if(cancellation.isCancelled) EngineEvent.Failed(ErrorCode.CANCELLED) else terminal) }
            finally { busy.set(false) }
        }
    }
}
