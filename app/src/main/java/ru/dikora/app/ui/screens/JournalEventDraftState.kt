package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType

internal data class JournalEventEditorSelection(
    val editingEvent: MutableState<JournalEventEntity?>,
    val creatingEvent: MutableState<Boolean>
)

@Composable
internal fun rememberJournalEventEditorSelection(outingId: String): JournalEventEditorSelection = key(outingId) {
    JournalEventEditorSelection(
        editingEvent = rememberSaveable(stateSaver = eventBaselineSaver(outingId)) {
            mutableStateOf<JournalEventEntity?>(null)
        },
        creatingEvent = rememberSaveable(stateSaver = Saver<Boolean, String>(
            save = { creating -> outingId.takeIf { creating } },
            restore = { restoredOwner -> restoredOwner == outingId }
        )) { mutableStateOf(false) }
    )
}

private fun eventBaselineSaver(outingId: String): Saver<JournalEventEntity?, Any> = mapSaver(
    save = { row ->
        if (row == null) emptyMap() else mapOf(
            "id" to row.id, "outingId" to row.outingId, "type" to row.type.name, "title" to row.title,
            "occurredAt" to row.occurredAt, "comment" to row.comment, "fishSpecies" to row.fishSpecies,
            "fishCount" to row.fishCount, "fishWeight" to row.fishWeight, "fishLength" to row.fishLength,
            "lure" to row.lure, "tackle" to row.tackle, "animalSpecies" to row.animalSpecies,
            "outcome" to row.huntOutcome?.name, "placeName" to row.placeName
        )
    },
    restore = { fields ->
        // Never bind a draft to a fresh baseline or another outing after recreation.
        if (fields["outingId"] != outingId) null else JournalEventEntity(
            id = fields["id"] as String, outingId = outingId,
            type = JournalEventType.valueOf(fields["type"] as String), title = fields["title"] as String,
            occurredAt = fields["occurredAt"] as Long, comment = fields["comment"] as String?,
            fishSpecies = fields["fishSpecies"] as String?, fishCount = fields["fishCount"] as Int?,
            fishWeight = fields["fishWeight"] as Double?, fishLength = fields["fishLength"] as Double?,
            lure = fields["lure"] as String?, tackle = fields["tackle"] as String?,
            animalSpecies = fields["animalSpecies"] as String?,
            huntOutcome = (fields["outcome"] as String?)?.let(HuntOutcome::valueOf),
            placeName = fields["placeName"] as String?
        )
    }
)

internal data class JournalEventTextFields(
    val type: MutableState<JournalEventType>,
    val title: MutableState<String>,
    val comment: MutableState<String>,
    val fishSpecies: MutableState<String>,
    val fishCount: MutableState<String>,
    val fishWeight: MutableState<String>,
    val fishLength: MutableState<String>,
    val lure: MutableState<String>,
    val tackle: MutableState<String>,
    val animalSpecies: MutableState<String>,
    val outcome: MutableState<HuntOutcome>,
    val placeName: MutableState<String>
)

@Composable
internal fun rememberJournalEventTextDraft(event: JournalEventEntity?): JournalEventTextFields = key(event?.outingId, event?.id) {
    JournalEventTextFields(
        type = rememberSaveable { mutableStateOf(event?.type ?: JournalEventType.NOTE) },
        title = rememberSaveable { mutableStateOf(event?.title.orEmpty()) },
        comment = rememberSaveable { mutableStateOf(event?.comment.orEmpty()) },
        fishSpecies = rememberSaveable { mutableStateOf(event?.fishSpecies.orEmpty()) },
        fishCount = rememberSaveable { mutableStateOf(event?.fishCount?.toString().orEmpty()) },
        fishWeight = rememberSaveable { mutableStateOf(event?.fishWeight?.toString().orEmpty()) },
        fishLength = rememberSaveable { mutableStateOf(event?.fishLength?.toString().orEmpty()) },
        lure = rememberSaveable { mutableStateOf(event?.lure.orEmpty()) },
        tackle = rememberSaveable { mutableStateOf(event?.tackle.orEmpty()) },
        animalSpecies = rememberSaveable { mutableStateOf(event?.animalSpecies.orEmpty()) },
        outcome = rememberSaveable { mutableStateOf(event?.huntOutcome ?: HuntOutcome.OBSERVATION) },
        placeName = rememberSaveable { mutableStateOf(event?.placeName.orEmpty()) }
    )

}
