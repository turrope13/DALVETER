package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.safety.SafetyChecklistItem
import ru.dikora.app.data.safety.SafetyChecklistKind
import ru.dikora.app.data.safety.SafetyRepository

@Composable
internal fun rememberSafetyChecklistEditSelection(repository: SafetyRepository): MutableState<Pair<SafetyChecklistKind, SafetyChecklistItem>?> =
    rememberSaveable(repository, stateSaver = ChecklistEditBaselineSaver) { mutableStateOf(null) }

private val ChecklistEditBaselineSaver = listSaver<Pair<SafetyChecklistKind, SafetyChecklistItem>?, Any>(
    save = { target ->
        if (target == null) emptyList() else listOf(
            target.first.name, target.second.id, target.second.title, target.second.checked
        )
    },
    restore = { values ->
        if (values.size != 4) null else {
            val kind = SafetyChecklistKind.entries.firstOrNull { it.name == values[0] }
            val id = (values[1] as? String)?.takeIf(String::isNotBlank)
            val title = values[2] as? String
            val checked = values[3] as? Boolean
            if (kind == null || id == null || title == null || checked == null) null
            else kind to SafetyChecklistItem(id, title, checked)
        }
    }
)

@Composable
internal fun rememberSafetyChecklistDraftText(title: String, initial: String): MutableState<String> =
    rememberSaveable(title, initial) { mutableStateOf(initial) }
