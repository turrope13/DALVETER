package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.editorToken

internal const val GEAR_KIT_NEW_DRAFT_KEY = "gear-kit:create"
internal fun gearKitEditDraftKey(id: String) = "gear-kit:edit:$id"

@Composable
internal fun rememberGearKitDraftRetention(): GearKitDraftRetention {
    val saved = rememberSaveableStateHolder()
    return remember(saved) { GearKitDraftRetention(saved) }
}

/** Temporary catalog errors may hide a kit dialog without ending its editing session. */
internal class GearKitDraftRetention(private val saved: SaveableStateHolder) {
    @Composable
    fun Content(sessionKey: String, catalogReady: Boolean, body: @Composable () -> Unit) {
        if (catalogReady) saved.SaveableStateProvider(sessionKey, content = body)
    }

    fun discard(sessionKey: String) = saved.removeState(sessionKey)
}

internal data class GearKitEditorDraftState(
    val expectedToken: String?,
    val name: MutableState<String>,
    val selectedItemIds: MutableState<Set<String>>
)

@Composable
internal fun rememberGearKitEditorDraft(initial: GearKit?): GearKitEditorDraftState =
    GearKitEditorDraftState(
        expectedToken = rememberSaveable(initial?.id) { initial?.editorToken().orEmpty() }.takeIf { it.isNotEmpty() },
        name = rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) },
        selectedItemIds = rememberSaveable(initial?.id,
            stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) {
            mutableStateOf(initial?.itemIds?.toSet().orEmpty())
        }
    )
