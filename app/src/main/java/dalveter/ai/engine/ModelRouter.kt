package dalveter.ai.engine

/** A candidate is eligible only after license, integrity and runtime checks. */
enum class Capability { TEXT, IMAGE, AUDIO }
enum class Mode { AUTO, LITE, SMART, PRO, CUSTOM }
data class Model(
    val id: String, val capabilities: Set<Capability>, val estimatedPeakMiB: Long,
    val priority: Int, val installed: Boolean = false, val integrityVerified: Boolean = false,
    val licenseReviewed: Boolean = false, val runtimeVerified: Boolean = false
) {
    init { require(id.isNotBlank()); require(estimatedPeakMiB > 0); require(capabilities.isNotEmpty()); require(priority in 1..3) }
}
data class Device(val availableMiB: Long, val reserveMiB: Long, val lowMemory: Boolean = false) {
    init { require(availableMiB >= 0 && reserveMiB >= 0) }
    val budgetMiB: Long get() = (availableMiB - reserveMiB).coerceAtLeast(0)
}
data class Request(val capability: Capability, val mode: Mode = Mode.AUTO, val customId: String? = null)
sealed interface Route {
    data class Local(val modelId: String): Route
    data class KnowledgeOnly(val reason: String): Route
    data class Unavailable(val reason: String): Route
}
class ModelRouter(models: List<Model>) {
    private val catalog = models.toList().also { require(it.map(Model::id).distinct().size == it.size) }
    fun select(request: Request, device: Device): Route {
        fun fallback(reason: String): Route = if (request.capability == Capability.TEXT) Route.KnowledgeOnly(reason) else Route.Unavailable(reason)
        val early = when {
            device.lowMemory -> "low_memory"
            request.mode == Mode.CUSTOM && request.customId.isNullOrBlank() -> "custom_id_missing"
            else -> null
        }
        if (early != null) return fallback(early)
        val eligible = catalog.filter {
            it.installed && it.integrityVerified && it.licenseReviewed && it.runtimeVerified &&
            request.capability in it.capabilities && it.estimatedPeakMiB <= device.budgetMiB &&
            when(request.mode) {
                Mode.LITE -> it.priority == 1
                Mode.SMART -> it.priority <= 2
                Mode.CUSTOM -> it.id == request.customId
                else -> true
            }
        }
        val chosen = eligible.sortedWith(compareByDescending<Model> { it.priority }.thenBy { it.estimatedPeakMiB }.thenBy { it.id }).firstOrNull()
        return chosen?.let { Route.Local(it.id) } ?: fallback("no_verified_compatible_model")
    }
}
