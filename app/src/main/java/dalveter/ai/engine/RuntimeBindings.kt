package dalveter.ai.engine
/** Boundary for a pinned, compiled native library; not a native implementation. */
interface LlamaNativeBinding {
    fun supports(artifact: Artifact): Boolean
    fun openGguf(path: String, artifact: Artifact, limits: RuntimeLimits, budget: RunBudget): RuntimeSession
}
class LlamaRuntimeProvider(private val binding: LlamaNativeBinding?) : RuntimeProvider {
    override val kind = Backend.LLAMA_CPP
    override fun supports(artifact: Artifact) = artifact.backend == kind && artifact.format == Format.GGUF && binding?.supports(artifact) == true
    override fun open(lease: ModelLease, artifact: Artifact, limits: RuntimeLimits, budget: RunBudget): RuntimeSession {
        budget.check()
        if (!supports(artifact)) throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
        return checkNotNull(binding).openGguf(lease.path,artifact,limits,budget)
    }
}
/** Boundary for LiteRT-LM, not the general-purpose LiteRT Interpreter. */
interface LiteRtLmBinding {
    fun supports(artifact: Artifact): Boolean
    fun openBundle(path: String, artifact: Artifact, limits: RuntimeLimits, budget: RunBudget): RuntimeSession
}
class LiteRtRuntimeProvider(private val binding: LiteRtLmBinding?) : RuntimeProvider {
    override val kind = Backend.LITERT
    override fun supports(artifact: Artifact) = artifact.backend == kind && artifact.format == Format.LITERT_BUNDLE && binding?.supports(artifact) == true
    override fun open(lease: ModelLease, artifact: Artifact, limits: RuntimeLimits, budget: RunBudget): RuntimeSession {
        budget.check()
        if (!supports(artifact)) throw BackendFailure(ErrorCode.BACKEND_UNAVAILABLE)
        return checkNotNull(binding).openBundle(lease.path,artifact,limits,budget)
    }
}
