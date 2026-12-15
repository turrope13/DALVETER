package ru.dikora.app.data.journal

/** Read-only snapshot diagnostics. Counts are row counts, not a repair instruction. */
internal data class JournalRowIntegrity(
    val orphanEvents: Int, val invalidPhotoLinks: Int,
    val invalidIdentities: Int, val incompatibleEvents: Int
)

internal fun inspectJournalRows(
    outings: List<OutingEntity>, events: List<JournalEventEntity>, photos: List<JournalPhotoEntity>
): JournalRowIntegrity {
    val outingCounts = outings.groupingBy { it.id }.eachCount()
    val eventCounts = events.groupingBy { it.id }.eachCount()
    val photoCounts = photos.groupingBy { it.id }.eachCount()
    val owners = outings.filter { it.id.isNotBlank() && outingCounts[it.id] == 1 }.associateBy { it.id }
    val validEvents = events.filter { it.id.isNotBlank() && eventCounts[it.id] == 1 &&
        isJournalEventCompatible(owners[it.outingId]?.kind, it.type) }.associateBy { it.id }
    return JournalRowIntegrity(
        events.count { it.outingId !in owners },
        photos.count { it.outingId !in owners || (it.eventId != null && validEvents[it.eventId]?.outingId != it.outingId) },
        outings.count { it.id.isBlank() || outingCounts[it.id] != 1 } +
            events.count { it.id.isBlank() || eventCounts[it.id] != 1 } +
            photos.count { it.id.isBlank() || photoCounts[it.id] != 1 },
        events.count { it.outingId in owners && !isJournalEventCompatible(owners[it.outingId]?.kind, it.type) }
    )
}
