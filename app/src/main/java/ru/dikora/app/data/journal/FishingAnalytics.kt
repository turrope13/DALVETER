package ru.dikora.app.data.journal


data class FishingLureStat(
    val lure: String,
    val recordedFish: Long,
    val outingCount: Int,
    val resultEntries: Int,
    val uncountedResultEntries: Int = 0
)

data class FishingAnalytics(
    val completedOutings: Int,
    val outingsWithRecordedCatch: Int,
    val outingsWithExplicitZeroCatch: Int,
    val outingsWithUnknownResult: Int,
    val lures: List<FishingLureStat>,
    val luresWithoutKnownCount: Int = 0
)

/** Descriptive journal statistics, not a prediction of lure effectiveness. */
fun calculateFishingAnalytics(
    outings: List<OutingEntity>,
    events: List<JournalEventEntity>
): FishingAnalytics {
    val confirmed = unambiguousJournalOutings(outings)
    val completed = confirmed.filter { it.kind == OutingKind.FISHING && it.status == OutingStatus.COMPLETED }
        .map { it.id }.toSet()
    // Resolve conflicts across the supplied outing scope before narrowing to completed fishing.
    val selection = selectJournalEvents(events, confirmed.mapTo(hashSetOf()) { it.id })
    val results = selection.events.filter { it.type == JournalEventType.FISHING_RESULT && it.outingId in completed }
    val byOuting = results.groupBy { it.outingId }
    var positive = 0
    var zero = 0
    for ((id, entries) in byOuting) {
        // A saved positive weight or length shows a catch, but cannot establish the fish count.
        if (entries.any { (it.fishCount ?: 0) > 0 ||
                it.fishWeight?.let { weight -> weight.isFinite() && weight > 0.0 } == true ||
                it.fishLength?.let { length -> length.isFinite() && length > 0.0 } == true }) {
            positive++
        } else if (id !in selection.affectedOutingIds && entries.all { it.fishCount == 0 }) {
            zero++
        }
    }
    val lureGroups = results.asSequence().filter { !it.lure.isNullOrBlank() }
        .groupBy { normalizeJournalSearchQuery(it.lure.orEmpty()) }.filterKeys { it.isNotBlank() }
    var unknownLures = 0
    val lures = lureGroups.mapNotNull { (_, entries) ->
        val valid = entries.filter { it.fishCount != null && it.fishCount >= 0 }
        if (valid.isEmpty()) {
            unknownLures++
            null
        } else {
            // Stable display spelling independent of database ordering. Only confirmed counts contribute.
            FishingLureStat(valid.map { it.lure.orEmpty().trim() }.minOrNull().orEmpty(),
                valid.sumOf { (it.fishCount ?: 0).toLong() },
                valid.map { it.outingId }.distinct().size, valid.size, entries.size - valid.size)
        }
    }.sortedWith(compareByDescending<FishingLureStat> { it.recordedFish }.thenBy { it.lure })
    return FishingAnalytics(completed.size, positive, zero, completed.size - positive - zero, lures, unknownLures)
}
