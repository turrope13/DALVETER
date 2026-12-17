package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.safety.SafetyChecklistItem
import ru.dikora.app.data.safety.SafetyChecklistKind
import ru.dikora.app.data.safety.SafetyRepository

@Composable
internal fun rememberSafetyChecklistEditSelection(repository: SafetyRepository): MutableState<Pair<SafetyChecklistKind, SafetyChecklistItem>?> =
    remember { mutableStateOf(null) }

@Composable
internal fun rememberSafetyChecklistDraftText(title: String, initial: String): MutableState<String> =
    rememberSaveable(title, initial) { mutableStateOf(initial) }
