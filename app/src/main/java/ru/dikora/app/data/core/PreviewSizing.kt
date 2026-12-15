package ru.dikora.app.data.core

/** Power-of-two sampling. Use ceil division, including dimensions just over the edge limit. */
internal fun previewSample(width: Int, height: Int, edge: Int): Int? {
    if (width <= 0 || height <= 0 || edge !in 64..2048) return null
    val longest = maxOf(width, height).toLong()
    var sample = 1
    while (longest > edge.toLong() * sample) sample *= 2
    return sample
}

/** Interleave source groups so a full journal does not crowd all later modules out of the preview. */
internal fun <T, K> balancedPreview(rows: List<T>, limit: Int, group: (T) -> K): List<T> {
    require(limit in 0..100)
    if (limit == 0) return emptyList()
    // Only the first `limit` groups can contribute, and no group can contribute
    // more than `limit` rows. Once that many groups are known, the first round fills
    // the preview; later rows cannot change its order. Avoid copying huge histories.
    val groups = LinkedHashMap<K, MutableList<T>>()
    for (row in rows) {
        val key = group(row)
        val bucket = groups.getOrPut(key) { mutableListOf() }
        if (bucket.size < limit) bucket.add(row)
        if (groups.size == limit) break
    }
    val cursors = groups.values.map { it.iterator() }
    val result = ArrayList<T>(limit)
    while (result.size < limit) {
        val start = result.size
        for (cursor in cursors) {
            if (cursor.hasNext()) result.add(cursor.next())
            if (result.size == limit) break
        }
        if (result.size == start) break
    }
    return result
}
