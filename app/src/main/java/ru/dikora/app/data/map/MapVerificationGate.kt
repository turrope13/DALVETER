package ru.dikora.app.data.map

/** Process-local exclusion for expensive map verification. Catalog index updates use their own lock. */
internal class MapVerificationGate {
    private val active = mutableSetOf<String>()
    @Synchronized fun acquire(id: String): Boolean = id.isNotBlank() && active.add(id)
    @Synchronized fun isActive(id: String): Boolean = id in active
    @Synchronized fun release(id: String) { active.remove(id) }
}
