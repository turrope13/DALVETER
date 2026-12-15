package ru.dikora.app.data.core

/** Read-only snapshot view. Identical copies collapse; conflicting identities never navigate. */
internal data class OfflineRecordReview<T>(val records: List<T>, val conflictCount: Int, val blankCount: Int) {
    val hasIssues: Boolean get() = conflictCount > 0 || blankCount > 0
}

internal fun <T> reviewOfflineRecords(rows: List<T>, id: (T) -> String): OfflineRecordReview<T> {
    val unique = linkedMapOf<String, T>()
    val conflicts = hashSetOf<String>()
    var blanks = 0
    for (row in rows) {
        val key = id(row)
        if (key.isBlank()) { blanks++; continue }
        if (key in conflicts) continue
        if (!unique.containsKey(key)) unique[key] = row
        else if (unique[key] != row) { unique.remove(key); conflicts.add(key) }
    }
    return OfflineRecordReview(unique.values.toList(), conflicts.size, blanks)
}

/** Never choose an arbitrary record when multiple active sessions exist. */
internal fun <T> uniqueActiveRecord(rows: List<T>, active: (T) -> Boolean): T? = rows.filter(active).singleOrNull()

internal fun <T> filterOfflineOverview(rows: List<T>, rawQuery: String, fields: (T) -> Sequence<String>): List<T> {
    val query = LocalTextQuery(rawQuery)
    if (!query.valid) return emptyList()
    if (query.matchesAll) return rows.toList()
    return rows.filter { query.matches(fields(it)) }
}
