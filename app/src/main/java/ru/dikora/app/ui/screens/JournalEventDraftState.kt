package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType

internal data class JournalEventEditorSelection(
    val editingEvent: MutableState<JournalEventEntity?>,
    val creatingEvent: MutableState<Boolean>
)

@Composable
internal fun rememberJournalEventEditorSelection(outingId: String): JournalEventEditorSelection =
    JournalEventEditorSelection(
        editingEvent = remember { mutableStateOf(null) },
        creatingEvent = remember { mutableStateOf(false) }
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
internal fun rememberJournalEventTextDraft(event: JournalEventEntity?): JournalEventTextFields =
    JournalEventTextFields(
        type = remember(event?.id) { mutableStateOf(event?.type ?: JournalEventType.NOTE) },
        title = remember(event?.id) { mutableStateOf(event?.title.orEmpty()) },
        comment = remember(event?.id) { mutableStateOf(event?.comment.orEmpty()) },
        fishSpecies = remember(event?.id) { mutableStateOf(event?.fishSpecies.orEmpty()) },
        fishCount = remember(event?.id) { mutableStateOf(event?.fishCount?.toString().orEmpty()) },
        fishWeight = remember(event?.id) { mutableStateOf(event?.fishWeight?.toString().orEmpty()) },
        fishLength = remember(event?.id) { mutableStateOf(event?.fishLength?.toString().orEmpty()) },
        lure = remember(event?.id) { mutableStateOf(event?.lure.orEmpty()) },
        tackle = remember(event?.id) { mutableStateOf(event?.tackle.orEmpty()) },
        animalSpecies = remember(event?.id) { mutableStateOf(event?.animalSpecies.orEmpty()) },
        outcome = remember(event?.id) { mutableStateOf(event?.huntOutcome ?: HuntOutcome.OBSERVATION) },
        placeName = remember(event?.id) { mutableStateOf(event?.placeName.orEmpty()) }
    )
