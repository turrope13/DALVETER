package dalveter.ai.engine

import java.net.URI

enum class Backend { LLAMA_CPP, LITERT }
enum class Format { GGUF, LITERT_BUNDLE }
data class Candidate(val family: String, val label: String, val tier: Int)
/** Discovery only; no URLs, licenses, or runtime support are asserted for unspecified artifacts. */
object CandidateCatalog {
    val entries get() = listOf(Candidate("gemma", "Gemma 4 E2B", 2), Candidate("gemma", "Gemma 4 E4B", 3),
        Candidate("qwen", "Qwen 3.5 0.8B", 1), Candidate("qwen", "Qwen 3.5 2B", 2),
        Candidate("qwen", "Qwen 3.5 4B", 3), Candidate("ministral", "Ministral 3 3B", 2))
}
private fun https(value: String): Boolean = runCatching { URI(value).let {
    it.scheme.equals("https", true) && !it.host.isNullOrBlank() && it.userInfo == null && it.fragment == null
} }.getOrDefault(false)
data class Artifact(
    val modelId: String, val revision: String, val sha256: String, val bytes: Long,
    val source: String, val licenseId: String, val licenseSource: String,
    val backend: Backend, val format: Format, val capabilities: Set<Capability>,
    val estimatedPeakMiB: Long, val priority: Int
) {
    init {
        require(modelId.matches(Regex("[A-Za-z0-9._-]{1,100}")))
        require(revision.isNotBlank() && revision.length <= 160)
        require(sha256.matches(Regex("[a-f0-9]{64}")) && bytes > 0)
        require(https(source) && https(licenseSource) && licenseId.isNotBlank())
        require(capabilities.isNotEmpty() && estimatedPeakMiB > 0 && priority in 1..3)
        require((backend == Backend.LLAMA_CPP && format == Format.GGUF) || (backend == Backend.LITERT && format == Format.LITERT_BUNDLE))
    }
}
/** Trusted host evidence; actual hashing, legal review and runtime probing belong to adapters. */
data class Evidence(val sha256: String, val bytes: Long, val installed: Boolean,
    val licenseReviewed: Boolean, val testedBackend: Backend?, val testedRevision: String?,
    val testedCapabilities: Set<Capability>)
class VerifiedCatalog(artifacts: List<Artifact>) {
    private val byId = artifacts.map { it.copy(capabilities=it.capabilities.toSet()) }.associateBy { it.modelId }
    init { require(byId.size == artifacts.size) }
    fun artifact(id: String): Artifact? = byId[id]?.let { it.copy(capabilities=it.capabilities.toSet()) }
    fun models(evidence: Map<String, Evidence>): List<Model> = byId.values.map { a ->
        val e = evidence[a.modelId]
        Model(a.modelId, a.capabilities.toSet(), a.estimatedPeakMiB, a.priority,
            installed=e?.installed == true, integrityVerified=e?.sha256 == a.sha256 && e.bytes == a.bytes,
            licenseReviewed=e?.licenseReviewed == true && e.sha256 == a.sha256 && e.testedRevision == a.revision,
            runtimeVerified=e?.testedBackend == a.backend && e.testedRevision == a.revision && e.testedCapabilities.containsAll(a.capabilities))
    }
}
