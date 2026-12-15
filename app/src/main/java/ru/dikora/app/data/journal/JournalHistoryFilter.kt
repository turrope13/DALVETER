package ru.dikora.app.data.journal

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import ru.dikora.app.data.core.LocalTextQuery

enum class JournalHistoryPeriod(val label: String) {
    ALL_DATES("Все даты"),
    CURRENT_MONTH("Текущий месяц"),
    LAST_30_DAYS("Последние 30 дней"),
    CURRENT_YEAR("Текущий год"),
    CUSTOM("Произвольный диапазон")
}

data class InclusiveJournalDateRange(
    val start: LocalDate,
    val endInclusive: LocalDate
)

sealed interface JournalDateRangeResolution {
    data class Valid(val range: InclusiveJournalDateRange?) : JournalDateRangeResolution
    data class Invalid(val message: String) : JournalDateRangeResolution
}

/** Resolves UI period choices using local calendar dates; custom bounds are inclusive. */
fun resolveJournalDateRange(
    period: JournalHistoryPeriod,
    today: LocalDate,
    customStart: LocalDate? = null,
    customEnd: LocalDate? = null
): JournalDateRangeResolution = when (period) {
    JournalHistoryPeriod.ALL_DATES -> JournalDateRangeResolution.Valid(null)
    JournalHistoryPeriod.CURRENT_MONTH -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
    )
    JournalHistoryPeriod.LAST_30_DAYS -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.minusDays(29), today)
    )
    JournalHistoryPeriod.CURRENT_YEAR -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.withDayOfYear(1), today.withDayOfYear(today.lengthOfYear()))
    )
    JournalHistoryPeriod.CUSTOM -> when {
        customStart == null || customEnd == null ->
            JournalDateRangeResolution.Invalid("Выбери начальную и конечную даты.")
        customEnd.isBefore(customStart) ->
            JournalDateRangeResolution.Invalid("Конечная дата не может быть раньше начальной.")
        else -> JournalDateRangeResolution.Valid(InclusiveJournalDateRange(customStart, customEnd))
    }
}

fun normalizeJournalSearchQuery(query: String): String = java.text.Normalizer.normalize(query, java.text.Normalizer.Form.NFC).lowercase(Locale.ROOT).replace('ё', 'е').replace(Regex("[\\s\\p{Z}]+"), " ").trim()

/** Searches persisted outing text and, when supplied by the app boundary, the real linked MAP place name. */
fun matchesJournalOutingSearch(outing: OutingEntity, query: String, relatedPlaceName: String? = null): Boolean {
    return matchesJournalQuery(outing, LocalTextQuery(query), relatedPlaceName)
}

/** Pure in-memory filter over Room's existing outing stream; never mutates the source rows. */
fun filterJournalOutings(
    outings: List<OutingEntity>,
    kind: OutingKind?,
    query: String,
    dateRange: InclusiveJournalDateRange?,
    zoneId: ZoneId,
    relatedPlaceNames: Map<String, String> = emptyMap()
): List<OutingEntity> {
    if (!LocalTextQuery(query).valid || (dateRange != null && dateRange.start > dateRange.endInclusive)) return emptyList()
    return JournalHistoryIndex(outings, zoneId, relatedPlaceNames).filter(kind, query, dateRange)
}

/** Ephemeral index of confirmed outings; rebuild when records, links or zone change. */
internal class JournalHistoryIndex(
    outings: List<OutingEntity>, zoneId: ZoneId, relatedPlaceNames: Map<String, String> = emptyMap()
) {
    private data class Row(val outing: OutingEntity, val date: LocalDate, val fields: List<String>)
    private val confirmed = unambiguousJournalOutings(outings)
    val excludedIdentities = outings.mapTo(hashSetOf()) { it.id }.size - confirmed.size
    private val rows = confirmed.map { outing ->
        Row(outing, java.time.Instant.ofEpochMilli(outing.startedAt).atZone(zoneId).toLocalDate(),
            listOfNotNull(outing.title, outing.note, outing.finalComment, outing.place, relatedPlaceNames[outing.id])
                .map { LocalTextQuery.normalize(it) })
    }
    fun filter(kind: OutingKind?, query: String, dateRange: InclusiveJournalDateRange?,
        favoriteIds: Set<String>? = null): List<OutingEntity> {
        val prepared = LocalTextQuery(query)
        if (!prepared.valid || favoriteIds?.isEmpty() == true || (dateRange != null && dateRange.start > dateRange.endInclusive)) return emptyList()
        return rows.asSequence().filter { row ->
            (kind == null || row.outing.kind == kind) &&
                (favoriteIds == null || row.outing.id in favoriteIds) &&
                (dateRange == null || row.date in dateRange.start..dateRange.endInclusive) &&
                (prepared.matchesAll || prepared.matchesNormalized(row.fields.asSequence()))
        }.map { it.outing }.toList()
    }
}

private fun matchesJournalQuery(outing: OutingEntity, query: LocalTextQuery, relatedPlaceName: String? = null): Boolean =
    query.matches(sequenceOf(outing.title, outing.note, outing.finalComment, outing.place, relatedPlaceName).filterNotNull())

/** Sort with deterministic tie-breaks; no persisted data is reordered. */
internal fun sortJournalHistory(outings: List<OutingEntity>, oldestFirst: Boolean): List<OutingEntity> =
    outings.sortedWith((if (oldestFirst) compareBy<OutingEntity> { it.startedAt }
        else compareByDescending<OutingEntity> { it.startedAt }).thenBy { it.id })

internal fun journalExcludedIdentityCount(outings: List<OutingEntity>): Int =
    outings.map { it.id }.distinct().size - unambiguousJournalOutings(outings).size
