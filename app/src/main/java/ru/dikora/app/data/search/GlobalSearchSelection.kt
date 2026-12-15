package ru.dikora.app.data.search

import java.time.Instant
import java.time.ZoneId

internal enum class SearchPeriod(val label: String) {
    ANY("Любой период"), LAST_30_DAYS("30 дней"), CURRENT_YEAR("Этот год")
}

/** Filters are applied to all matching local rows BEFORE the bounded selection. */
internal data class GlobalSearchSelection(
    val module: GlobalSearchModule = GlobalSearchModule.ALL,
    val favoritesOnly: Boolean = false,
    val recentOnly: Boolean = false,
    val period: SearchPeriod = SearchPeriod.ANY,
    val category: String? = null,
    val status: String? = null,
    val photosOnly: Boolean = false,
    val linkedOnly: Boolean = false,
    val sort: GlobalSearchSort = GlobalSearchSort.RELEVANCE
) {
    fun includesModule(row: GlobalSearchResult): Boolean = module == GlobalSearchModule.ALL || module == row.module
    fun matches(row: GlobalSearchResult, now: Long, yearStart: Long): Boolean {
        if (!includesModule(row) || favoritesOnly && row.isFavorite != true) return false
        if ((module == GlobalSearchModule.COMMUNITY || module == GlobalSearchModule.KNOWLEDGE) && (photosOnly && row.hasPhotos != true || linkedOnly && row.hasLinks != true)) return false
        if (category != null && row.category != category || status != null && row.status != status) return false
        fun inWindow(start: Long): Boolean = row.timestamp?.let { it > 0 && it in start..now } == true
        if (recentOnly && !inWindow(windowStart(now, 7))) return false
        return when (period) {
            SearchPeriod.ANY -> true
            SearchPeriod.LAST_30_DAYS -> inWindow(windowStart(now, 30))
            SearchPeriod.CURRENT_YEAR -> inWindow(yearStart)
        }
    }
}

private fun windowStart(now: Long, days: Int): Long {
    val span = days * 86_400_000L
    return if (now < Long.MIN_VALUE + span) Long.MIN_VALUE else now - span
}

/** Date windows use one clock snapshot per search, including the user's local year. */
internal fun searchYearStart(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(now).atZone(zone).toLocalDate().withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli()

/** Bounded memory per module; facet choices are collected before the active filters,
 * so a filter yielding no hits can be changed without typing a different query. */
internal class GlobalSearchCollector(
    private val selection: GlobalSearchSelection,
    private val now: Long,
    private val yearStart: Long,
    private val limit: Int = 40,
    private val facetLimit: Int = 8
) {
    init { require(limit > 0 && facetLimit > 0) }
    private val order = preparedGlobalSearchOrder(selection.sort)
    private val buckets = linkedMapOf<GlobalSearchModule, BoundedSearchResults<PreparedGlobalSearchResult>>()
    private val counts = linkedMapOf<GlobalSearchModule, Int>()
    private val categories = linkedSetOf<String>()
    private val statuses = linkedSetOf<String>()
    fun add(row: GlobalSearchResult) {
        if (!selection.includesModule(row)) return
        if (categories.size < facetLimit) row.category?.takeIf(String::isNotBlank)?.let(categories::add)
        if (statuses.size < facetLimit) row.status?.takeIf(String::isNotBlank)?.let(statuses::add)
        if (!selection.matches(row, now, yearStart)) return
        counts[row.module] = (counts[row.module] ?: 0) + 1
        buckets.getOrPut(row.module) { BoundedSearchResults(limit, order) }.add(PreparedGlobalSearchResult(row))
    }
    fun finish(errors: Map<GlobalSearchModule, String> = emptyMap(), warnings: Map<GlobalSearchModule, String> = emptyMap()): GlobalSearchLoad =
        GlobalSearchLoad(buckets.values.flatMap { it.sorted() }.sortedWith(order).map { it.row }, errors, warnings,
            buckets.filterValues { it.truncated }.keys.toSet(), categories.toList(), statuses.toList(), counts.toMap())
}
