package dalveter.intelligence

/** Opt-in memory of explicit article bookmarks and preferences only. No raw queries, coordinates or telemetry. */
private val memoryId = Regex("[A-Za-z0-9._:-]{1,128}")
data class MemorySettings(val enabled: Boolean = false, val preferences: AssistantPreferences = AssistantPreferences())
class MemorySnapshot(val revision: Long = 0, val settings: MemorySettings = MemorySettings(), bookmarks: Collection<String> = emptyList()) {
    val bookmarks: Set<String> = java.util.Collections.unmodifiableSet(bookmarks.toSet())
    init { require(revision in 0 until Long.MAX_VALUE); require(bookmarks.size <= 500 && bookmarks.all { memoryId.matches(it) }); require(settings.enabled || bookmarks.isEmpty()) }
}
/** Caller must provide atomic compare-and-set semantics and app-private storage for a persistent implementation. */
interface MemoryStore {
    fun load(): MemorySnapshot
    fun compareAndSet(expectedRevision: Long, next: MemorySnapshot): Boolean
}
class InMemoryStore : MemoryStore {
    private var current = MemorySnapshot()
    @Synchronized override fun load() = current
    @Synchronized override fun compareAndSet(expectedRevision: Long, next: MemorySnapshot): Boolean {
        if (current.revision != expectedRevision) return false
        require(next.revision == expectedRevision + 1)
        current = next
        return true
    }
}
enum class MemoryChange { APPLIED, CONFLICT, DISABLED, LIMIT }
class PersonalMemory(private val store: MemoryStore) {
    fun snapshot() = store.load()
    private fun commit(old: MemorySnapshot, settings: MemorySettings, bookmarks: Collection<String>): MemoryChange =
        if (store.compareAndSet(old.revision, MemorySnapshot(old.revision + 1, settings, bookmarks))) MemoryChange.APPLIED else MemoryChange.CONFLICT
    fun configure(settings: MemorySettings): MemoryChange {
        val old = snapshot()
        return commit(old, settings, if (settings.enabled) old.bookmarks else emptySet())
    }
    fun bookmark(id: String, saved: Boolean): MemoryChange {
        require(memoryId.matches(id))
        val old = snapshot()
        val next = if (saved) old.bookmarks + id else old.bookmarks - id
        return when {
            !old.settings.enabled -> MemoryChange.DISABLED
            next.size > 500 -> MemoryChange.LIMIT
            else -> commit(old, old.settings, next)
        }
    }
    /** Clear all explicit data and disable memory; the host must purge old persistent copies separately. */
    fun reset(): MemoryChange { val old = snapshot(); return commit(old, MemorySettings(), emptySet()) }
}
/** Versioned, bounded, deterministic representation for a storage adapter. Not encryption. */
object MemoryCodec {
    fun encode(snapshot: MemorySnapshot): String = buildString {
        append("DALVETER-MEMORY-1\n${snapshot.revision}\n${snapshot.settings.enabled}\n${snapshot.settings.preferences.compact}\n${snapshot.settings.preferences.resultLimit}\n")
        snapshot.bookmarks.sorted().forEach { append(it).append('\n') }
    }
    fun decode(encoded: String): MemorySnapshot {
        require(encoded.length <= 66000 && encoded.endsWith('\n'))
        val lines = encoded.dropLast(1).split('\n')
        require(lines.size in 5..505 && lines[0] == "DALVETER-MEMORY-1")
        fun bool(s: String): Boolean { require(s == "true" || s == "false"); return s == "true" }
        val ids = lines.drop(5); require(ids.size == ids.distinct().size)
        return MemorySnapshot(lines[1].toLong(), MemorySettings(bool(lines[2]), AssistantPreferences(bool(lines[3]),lines[4].toInt())),ids)
    }
}
