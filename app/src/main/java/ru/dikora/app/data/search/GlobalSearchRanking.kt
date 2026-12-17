package ru.dikora.app.data.search

import java.util.Locale

internal const val GLOBAL_SEARCH_QUERY_LIMIT = 256

internal fun boundedGlobalSearchInput(raw: String): String = raw.take(GLOBAL_SEARCH_QUERY_LIMIT + 1)

internal fun isGlobalSearchInputTooLong(raw: String): Boolean = raw.length > GLOBAL_SEARCH_QUERY_LIMIT
internal fun normalizeGlobalSearch(value: String): String = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFC)
    .lowercase(Locale.ROOT).replace('ё', 'е').replace(SEARCH_WHITESPACE, " ").trim()
private val SEARCH_WHITESPACE = Regex("[\\s\\p{Z}]+")
internal fun normalize(value: String): String = normalizeGlobalSearch(value)
internal fun sanitizeText(value: String): String = ru.dikora.app.data.core.redactSensitiveText(value)
    .replace(SEARCH_WHITESPACE, " ")
    .trim()
/** Exact and prefix hits retain their existing priority. Multiple terms may match
 * different redacted fields; raw phone numbers and coordinates are not indexed. */
private val REDACTION_MARKERS = Regex("\\[(?:контакт скрыт|координаты скрыты|скрыто)\\]", RegexOption.IGNORE_CASE)
private fun searchableText(value: String): String = normalize(REDACTION_MARKERS.replace(sanitizeText(value), " "))

/** Prepared once per request, including the term list. No raw fields retained. */
internal class PreparedGlobalSearchQuery(private val normalizedQuery: String, private val checkCancellation: () -> Unit = {}) {
    private val terms = normalizedQuery.split(' ').filter(String::isNotBlank).distinct()
    fun relevance(title: String, fields: List<String>): Int? {
        if (normalizedQuery.isBlank() || normalizedQuery.length > GLOBAL_SEARCH_QUERY_LIMIT) return null
        checkCancellation()
        val normalizedTitle = searchableText(title)
        if (normalizedTitle == normalizedQuery) return 0
        if (normalizedTitle.startsWith(normalizedQuery)) return 1
        val missing = terms.toMutableSet()
        if (normalizedTitle.contains(normalizedQuery)) return 2
        missing.removeAll { normalizedTitle.contains(it) }
        for (raw in fields) {
            checkCancellation()
            if (raw == title) continue // the title was already sanitized and checked
            val field = searchableText(raw)
            if (field.contains(normalizedQuery)) return 2
            if (missing.isNotEmpty()) missing.removeAll { field.contains(it) }
        }
        return if (terms.size > 1 && missing.isEmpty()) 3 else null
    }
}
internal fun globalSearchRelevance(normalizedQuery: String, title: String, fields: List<String>): Int? =
    PreparedGlobalSearchQuery(normalizedQuery).relevance(title, fields)

/** Retains only the best rows, with original encounter order for equal ranks. */
internal class BoundedSearchResults<T>(private val limit: Int, private val order: Comparator<T>) {
    init { require(limit > 0) }
    private data class Ranked<T>(val value: T, val sequence: Long)
    private val ranking = Comparator<Ranked<T>> { a, b ->
        order.compare(a.value, b.value).takeIf { it != 0 } ?: a.sequence.compareTo(b.sequence)
    }
    private val heap = java.util.PriorityQueue<Ranked<T>>(limit, ranking.reversed())
    private var sequence = 0L
    var truncated = false
        private set
    fun add(value: T) {
        val row = Ranked(value, sequence++)
        if (heap.size < limit) heap.add(row)
        else {
            truncated = true
            if (ranking.compare(row, heap.peek()) < 0) {
                heap.poll()
                heap.add(row)
            }
        }
    }
    fun sorted(): List<T> = heap.sortedWith(ranking).map { it.value }
}

internal enum class GlobalSearchSort(val label: String) {
    RELEVANCE("По совпадению"), NEWEST("Сначала новые"), OLDEST("Сначала старые"), TITLE("По названию")
}

/** Sort only the bounded local result set. Missing or invalid timestamps are last. */
internal fun sortGlobalSearchResults(rows: List<GlobalSearchResult>, sort: GlobalSearchSort): List<GlobalSearchResult> {
    if (sort == GlobalSearchSort.RELEVANCE) return rows
    // Normalize once per row rather than on every comparator invocation.
    data class SortRow(val result: GlobalSearchResult, val title: String, val date: Long?)
    val prepared = rows.map { SortRow(it, normalizeGlobalSearch(it.title), it.timestamp?.takeIf { time -> time > 0L }) }
    val fallback = compareBy<SortRow> { it.result.relevance }.thenBy { it.title }.thenBy { it.result.resultKey }
    // An explicit missing flag avoids collision with a real Long.MAX_VALUE timestamp.
    val knownFirst = compareBy<SortRow> { it.date == null }
    val order = when (sort) {
        GlobalSearchSort.RELEVANCE -> error("Handled above")
        GlobalSearchSort.NEWEST -> knownFirst.thenByDescending { it.date }.then(fallback)
        GlobalSearchSort.OLDEST -> knownFirst.thenBy { it.date }.then(fallback)
        GlobalSearchSort.TITLE -> compareBy<SortRow> { it.title }.then(fallback)
    }
    return prepared.sortedWith(order).map { it.result }
}

/** Prepared once per accepted result, rather than normalizing titles on every heap comparison. */
internal data class PreparedGlobalSearchResult(val row: GlobalSearchResult) {
    val title = normalizeGlobalSearch(row.title)
    val date = row.timestamp?.takeIf { it > 0L }
}
internal fun preparedGlobalSearchOrder(sort: GlobalSearchSort): Comparator<PreparedGlobalSearchResult> {
    val fallback = compareBy<PreparedGlobalSearchResult> { it.row.relevance }.thenBy { it.title }.thenBy { it.row.resultKey }
    val knownFirst = compareBy<PreparedGlobalSearchResult> { it.date == null }
    return when (sort) {
        GlobalSearchSort.RELEVANCE -> compareBy<PreparedGlobalSearchResult> { it.row.relevance }.thenByDescending { it.date }.thenBy { it.title }.thenBy { it.row.resultKey }
        GlobalSearchSort.NEWEST -> knownFirst.thenByDescending { it.date }.then(fallback)
        GlobalSearchSort.OLDEST -> knownFirst.thenBy { it.date }.then(fallback)
        GlobalSearchSort.TITLE -> compareBy<PreparedGlobalSearchResult> { it.title }.then(fallback)
    }
}
internal fun globalSearchOrder(sort: GlobalSearchSort): Comparator<GlobalSearchResult> {
    val order = preparedGlobalSearchOrder(sort)
    return Comparator { a, b -> order.compare(PreparedGlobalSearchResult(a), PreparedGlobalSearchResult(b)) }
}
