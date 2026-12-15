package ru.dikora.app.data.search

/** Caller serializes access. Time is monotonic elapsed milliseconds, not a wall clock. */
internal class ExpiringSearchCache<T : Any>(private val ttlMillis: Long) {
    init { require(ttlMillis > 0) }
    private var entry: Pair<T, Long>? = null
    fun put(value: T, now: Long) { entry = value to now }
    fun get(now: Long): T? {
        val (value, savedAt) = entry ?: return null
        val age = now - savedAt
        if (now < savedAt || age < 0L || age >= ttlMillis) {
            clear()
            return null
        }
        return value
    }
    fun clear() { entry = null }
}

/** A generation accompanies both freshly read and cached data. A read that overlaps
 * invalidate cannot repopulate the cache or be published as a current result. */
internal data class SearchSnapshot<T : Any>(val generation: Long, val value: T)
internal class SearchSnapshotCache<T : Any>(ttlMillis: Long) {
    private val cache = ExpiringSearchCache<SearchSnapshot<T>>(ttlMillis)
    private var generation = 0L
    @Synchronized fun invalidate() { generation++; cache.clear() }
    @Synchronized fun begin(): Long = generation
    @Synchronized fun cached(now: Long): SearchSnapshot<T>? = cache.get(now)
    @Synchronized fun complete(start: Long, value: T, healthy: Boolean, now: Long): SearchSnapshot<T> {
        val snapshot = SearchSnapshot(start, value)
        if (start == generation) {
            if (healthy) cache.put(snapshot, now) else cache.clear()
        }
        return snapshot
    }
    @Synchronized fun isCurrent(snapshot: SearchSnapshot<T>): Boolean = snapshot.generation == generation
}
