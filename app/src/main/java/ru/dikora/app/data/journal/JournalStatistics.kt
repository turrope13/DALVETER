package ru.dikora.app.data.journal

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class JournalSpeciesStatistics(val species: String, val recordedCount: Long, val resultEntries: Int,
    val validCountEntries: Int = resultEntries) {
    val recordedCountOrNull: Long? get() = recordedCount.takeIf { validCountEntries > 0 }
    val uncountedResultEntries: Int get() = resultEntries - validCountEntries
}
data class JournalStatistics(
    val totalOutings: Int,
    val completedOutings: Int,
    val outingsByKind: Map<OutingKind, Int>,
    val outingsByMonth: Map<YearMonth, Int>,
    val recordedFishCount: Long,
    val fishingResultsWithoutValidCount: Int,
    val species: List<JournalSpeciesStatistics>,
    val excludedFishingResults: Int = 0,
    val validFishingCountEntries: Int = 0,
    val ambiguousFishingResultIds: Int = 0,
    val fishingOutingsWithoutKnownCount: Int = 0
) {
    /** Zero is evidence only when at least one valid count was actually saved. */
    val recordedFishCountOrNull: Long? get() = recordedFishCount.takeIf { validFishingCountEntries > 0 }
    val catchPartial: Boolean get() = fishingResultsWithoutValidCount > 0 || excludedFishingResults > 0 ||
        ambiguousFishingResultIds > 0 || fishingOutingsWithoutKnownCount > 0
}

/** Read-only statistics over the supplied outing selection; missing counts are never invented. */
fun calculateJournalStatistics(
    outings: List<OutingEntity>,
    events: List<JournalEventEntity>,
    zoneId: ZoneId
): JournalStatistics {
    val uniqueOutings = unambiguousJournalOutings(outings)
    val ids = uniqueOutings.mapTo(hashSetOf()) { it.id }
    val fishingIds = uniqueOutings.filter { it.kind == OutingKind.FISHING }.mapTo(hashSetOf()) { it.id }
    val selection = selectJournalEvents(events, ids)
    val fishingResults = selection.events.filter { it.type == JournalEventType.FISHING_RESULT }
    val results = fishingResults.filter { it.outingId in fishingIds }
    val valid = results.filter { it.fishCount != null && it.fishCount >= 0 }
    val knownOutingIds = valid.mapTo(hashSetOf()) { it.outingId }
    val ambiguousFishingIds = events.asSequence().filter {
        it.type == JournalEventType.FISHING_RESULT && it.outingId in fishingIds && it.id in selection.ambiguousIds
    }.map { it.id }.toSet()
    val species = results.filter { !it.fishSpecies.isNullOrBlank() }
        .groupBy { normalizeJournalSearchQuery(it.fishSpecies.orEmpty()) }
        .filterKeys { it.isNotBlank() }
        .map { (_, entries) ->
            val known = entries.filter { it.fishCount != null && it.fishCount >= 0 }
            JournalSpeciesStatistics(entries.minOf { it.fishSpecies.orEmpty().trim() },
                known.sumOf { (it.fishCount ?: 0).toLong() }, entries.size, known.size)
        }.sortedWith(compareByDescending<JournalSpeciesStatistics> { it.recordedCount }.thenBy { it.species })
    return JournalStatistics(
        uniqueOutings.size,
        uniqueOutings.count { it.status == OutingStatus.COMPLETED },
        uniqueOutings.groupingBy { it.kind }.eachCount(),
        uniqueOutings.groupingBy { YearMonth.from(Instant.ofEpochMilli(it.startedAt).atZone(zoneId)) }.eachCount().toSortedMap(),
        results.sumOf { (it.fishCount ?: 0).coerceAtLeast(0).toLong() },
        results.count { it.fishCount == null || it.fishCount < 0 },
        species,
        fishingResults.size - results.size,
        valid.size,
        ambiguousFishingIds.size,
        fishingIds.count { it !in knownOutingIds }
    )
}

/** Counts journal events, never the number of animals or success of a trip. */
data class HuntingJournalSummary(val observations: Int, val harvestEvents: Int, val unknownOutcome: Int,
    val wrongOutingKind: Int, val ambiguousEventIds: Int) {
    val totalEvents: Int get() = observations + harvestEvents + unknownOutcome
}

fun calculateHuntingJournalSummary(outings: List<OutingEntity>, events: List<JournalEventEntity>): HuntingJournalSummary {
    val confirmed = unambiguousJournalOutings(outings)
    val ids = confirmed.mapTo(hashSetOf()) { it.id }
    val huntingIds = confirmed.filter { it.kind == OutingKind.HUNTING }.mapTo(hashSetOf()) { it.id }
    val selection = selectJournalEvents(events, ids)
    val huntEvents = selection.events.filter { it.type == JournalEventType.HUNT_OBSERVATION }
    val valid = huntEvents.filter { it.outingId in huntingIds }
    val ambiguous = events.asSequence().filter {
        it.type == JournalEventType.HUNT_OBSERVATION && it.outingId in huntingIds && it.id in selection.ambiguousIds
    }.map { it.id }.toSet().size
    return HuntingJournalSummary(valid.count { it.huntOutcome == HuntOutcome.OBSERVATION },
        valid.count { it.huntOutcome == HuntOutcome.HARVEST }, valid.count { it.huntOutcome == null },
        huntEvents.size - valid.size, ambiguous)
}

/** Six contiguous calendar months ending in the current month; zero months are retained. */
fun recentJournalCalendarMonths(
    outings: List<OutingEntity>, kind: OutingKind?, today: java.time.LocalDate, zoneId: ZoneId
): Map<YearMonth, Int> {
    val end = YearMonth.from(today)
    val counts = linkedMapOf<YearMonth, Int>()
    for (offset in 5 downTo 0) counts[end.minusMonths(offset.toLong())] = 0
    for (outing in unambiguousJournalOutings(outings)) {
        if (kind != null && outing.kind != kind) continue
        val date = Instant.ofEpochMilli(outing.startedAt).atZone(zoneId).toLocalDate()
        if (date > today) continue
        val month = YearMonth.from(date)
        counts[month]?.let { counts[month] = it + 1 }
    }
    return counts.toMap()
}
