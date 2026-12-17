package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityEditorDraftBaseline

internal class CommunityEditorSession(draftSeed: CommunityDraft? = null, originallyConfirmed: Boolean = false) {
    val open = mutableStateOf(draftSeed != null)
    val draft = mutableStateOf(draftSeed)
    val baseline = mutableStateOf(draftSeed?.let {
        CommunityEditorDraftBaseline(it.id, it.takeIf { originallyConfirmed })
    })
    var recoveringText = draftSeed != null
}

@Composable
internal fun rememberCommunityEditorSession(canRecoverText: () -> Boolean): CommunityEditorSession =
    remember { CommunityEditorSession() }

@Composable
internal fun <T> rememberCommunityEditorInput(draftId: String, initial: T): MutableState<T> =
    remember(draftId) { mutableStateOf(initial) }

@Composable
internal fun CommunityEditorAutosave(draft: CommunityDraft, changed: Boolean, recoveringText: Boolean,
    onPending: () -> Unit, onAutoSave: (CommunityDraft) -> Unit) {
    LaunchedEffect(draft.id, draft) {
        if (!changed) return@LaunchedEffect
        onPending()
        delay(700)
        onAutoSave(draft)
    }
}
