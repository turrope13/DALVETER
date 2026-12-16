package dalveter.intelligence

/** Caller provides timestamps and source IDs. No network, location or clock access. */
enum class Freshness { UNKNOWN, FRESH, STALE, FUTURE }
data class Observation<T>(val value: T, val source: String, val observedEpochSeconds: Long?) {
    init { require(source.isNotBlank() && source.length <= 256); require(observedEpochSeconds == null || observedEpochSeconds >= 0) }
    fun freshness(nowEpochSeconds: Long, maxAgeSeconds: Long): Freshness {
        require(nowEpochSeconds >= 0 && maxAgeSeconds >= 0)
        val observed = observedEpochSeconds
        return if (observed == null) Freshness.UNKNOWN
            else if (observed > nowEpochSeconds) Freshness.FUTURE
            else if (nowEpochSeconds - observed <= maxAgeSeconds) Freshness.FRESH
            else Freshness.STALE
    }
}
data class FieldContext(val batteryPercent: Observation<Int>? = null, val offlineMap: Observation<Boolean>? = null, val contactPlan: Observation<Boolean>? = null) {
    init { require(batteryPercent == null || batteryPercent.value in 0..100) }
}
data class ContextNotice(val key: String, val freshness: Freshness, val message: String, val source: String?)
object ContextAdvisor {
    fun inspect(context: FieldContext, nowEpochSeconds: Long, maxAgeSeconds: Long): List<ContextNotice> {
        require(nowEpochSeconds >= 0 && maxAgeSeconds >= 0)
        fun <T> notice(key: String, label: String, obs: Observation<T>?, describe: (T) -> String): ContextNotice {
            val state = obs?.freshness(nowEpochSeconds, maxAgeSeconds) ?: Freshness.UNKNOWN
            val msg = when (state) {
                Freshness.FRESH -> "$label: ${describe(requireNotNull(obs).value)}."
                Freshness.STALE -> "$label: данные устарели, перепроверьте."
                Freshness.FUTURE -> "$label: некорректная отметка времени."
                Freshness.UNKNOWN -> "$label: актуальность не подтверждена."
            }
            return ContextNotice(key, state, msg, obs?.source)
        }
        return listOf(notice("battery", "Заряд", context.batteryPercent) { "$it% по данным источника" }, notice("map", "Офлайн-карта", context.offlineMap) { if (it) "отмечена как доступная" else "отмечена как отсутствующая" }, notice("contact", "План связи", context.contactPlan) { if (it) "отмечен пользователем" else "не подтверждён" })
    }
}

/** Stores only explicit ephemeral preferences, never queries or coordinates. */
data class AssistantPreferences(val compact: Boolean = false, val resultLimit: Int = 5) { init { require(resultLimit in 1..20) } }
class AssistantSession(private val assistant: Assistant, initial: AssistantPreferences = AssistantPreferences()) {
    var preferences: AssistantPreferences = initial
        private set
    fun configure(value: AssistantPreferences) { preferences = value }
    fun reset() { preferences = AssistantPreferences() }
    fun answer(query: String): Reply {
        // Never shorten emergency or safety text. Compact controls only result count.
        return assistant.answer(query, if (preferences.compact) minOf(2, preferences.resultLimit) else preferences.resultLimit)
    }
}
