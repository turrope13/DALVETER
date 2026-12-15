package ru.dikora.app.data.journal

/** Identical repeated rows are safe to collapse. Conflicting identities must not become facts. */
internal fun unambiguousJournalOutings(outings: List<OutingEntity>): List<OutingEntity> =
    outings.distinct().filter { it.id.isNotBlank() }.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }

internal data class JournalEventSelection(
    val events: List<JournalEventEntity>,
    val ambiguousIds: Set<String>,
    val affectedOutingIds: Set<String>
)

/** Resolve globally before filtering to a period or outing, including conflicts with orphan rows. */
internal fun selectJournalEvents(events: List<JournalEventEntity>, outingIds: Set<String>): JournalEventSelection {
    val confirmed = linkedMapOf<String, JournalEventEntity>()
    val rejected = linkedSetOf<String>()
    val affected = hashSetOf<String>()
    for (event in events) {
        val id = event.id
        if (id.isBlank() || id in rejected) {
            rejected.add(id)
            if (event.outingId in outingIds) affected.add(event.outingId)
            continue
        }
        val previous = confirmed[id]
        if (previous == null) confirmed[id] = event
        else if (previous != event) {
            confirmed.remove(id)
            rejected.add(id)
            if (previous.outingId in outingIds) affected.add(previous.outingId)
            if (event.outingId in outingIds) affected.add(event.outingId)
        }
    }
    // Expose only conflicts relevant to the selected scope, not unrelated private data.
    val relevantRejected = events.asSequence().filter { it.outingId in outingIds && it.id in rejected }
        .map { it.id }.toSet()
    return JournalEventSelection(confirmed.values.filter { it.outingId in outingIds }, relevantRejected, affected)
}

internal fun selectedFishingResults(events: List<JournalEventEntity>, outingIds: Set<String>): List<JournalEventEntity> =
    selectJournalEvents(events, outingIds).events.filter { it.type == JournalEventType.FISHING_RESULT }

/** A domain-specific observation must agree with the parent outing. */
internal fun isJournalEventCompatible(kind: OutingKind?, type: JournalEventType): Boolean =
    kind != null && when (type) {
        JournalEventType.FISHING_RESULT -> kind == OutingKind.FISHING
        JournalEventType.HUNT_OBSERVATION -> kind == OutingKind.HUNTING
        else -> true
    }
