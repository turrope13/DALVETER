package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityEditorDraftBaseline
import ru.dikora.app.data.community.CommunityPlaceDisclosure
import ru.dikora.app.data.community.CommunityPostType
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityVisibility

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
    rememberSaveable(saver = communityTextSessionSaver(canRecoverText)) { CommunityEditorSession() }

/** Android instance state only. Rows with actual/pending media are deliberately outside this path. */
private fun communityTextSessionSaver(canRecoverText: () -> Boolean) =
    listSaver<CommunityEditorSession, Any?>(
        save = { editor ->
            val draft = editor.draft.value
            val baseline = editor.baseline.value
            val committed = baseline?.committed
            val anchor = committed ?: draft
            if (!editor.open.value || !canRecoverText() || draft == null || baseline == null ||
                baseline.draftId != draft.id || anchor == null || anchor.id != draft.id ||
                draft.photoFileNames.isNotEmpty() || anchor.photoFileNames.isNotEmpty() ||
                anchor.status == CommunityDraftStatus.PUBLISHED || !anchor.fitsExistingTextEditorBounds()
            ) emptyList()
            else listOf(
                committed != null, anchor.id, anchor.title, anchor.body, anchor.type.name, ArrayList(anchor.tags),
                anchor.happenedAt, anchor.outingId, anchor.mapPlaceId, anchor.gearItemId, anchor.gearKitId,
                anchor.knowledgeArticleId, anchor.weatherObservationId, anchor.region, anchor.placeDisclosure.name,
                anchor.visibility.name, anchor.status.name, anchor.photoPrivacyConfirmed, anchor.coordinateDisclosureConfirmed,
                anchor.serverPostId, anchor.createdAt, anchor.updatedAt
            )
        },
        restore = { values ->
            if (values.size != 22) null else try {
                val confirmed = values[0] as Boolean
                val row = CommunityDraft(
                    id = values[1] as String, title = values[2] as String, body = values[3] as String,
                    type = CommunityPostType.valueOf(values[4] as String),
                    tags = (values[5] as List<*>).map { it as String }, happenedAt = values[6] as Long,
                    outingId = values[7] as String?, mapPlaceId = values[8] as String?,
                    gearItemId = values[9] as String?, gearKitId = values[10] as String?,
                    knowledgeArticleId = values[11] as String?, weatherObservationId = values[12] as String?,
                    region = values[13] as String, placeDisclosure = CommunityPlaceDisclosure.valueOf(values[14] as String),
                    visibility = CommunityVisibility.valueOf(values[15] as String),
                    status = CommunityDraftStatus.valueOf(values[16] as String),
                    photoPrivacyConfirmed = values[17] as Boolean, coordinateDisclosureConfirmed = values[18] as Boolean,
                    serverPostId = values[19] as String?, createdAt = values[20] as Long, updatedAt = values[21] as Long
                )
                CommunityEditorSession(row, confirmed)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: ClassCastException) {
                null
            }
        }
    )

@Composable
internal fun <T> rememberCommunityEditorInput(draftId: String, initial: T): MutableState<T> =
    key(draftId) { rememberSaveable { mutableStateOf(initial) } }

@Composable
internal fun CommunityEditorAutosave(draft: CommunityDraft, changed: Boolean, recoveringText: Boolean,
    onPending: () -> Unit, onAutoSave: (CommunityDraft) -> Unit) {
    val restoredFirstFrame = remember(draft.id) { mutableStateOf(recoveringText) }
    LaunchedEffect(draft.id, draft) {
        // Restoring already-typed content is not a user edit or a reason to repeat an uncertain write.
        if (restoredFirstFrame.value) {
            restoredFirstFrame.value = false
            return@LaunchedEffect
        }
        if (!changed) return@LaunchedEffect
        onPending()
        delay(700)
        onAutoSave(draft)
    }
}

// Ordinary text already uses the existing widget/store bounds. Reject abnormal legacy anchors without truncation.
private fun CommunityDraft.fitsExistingTextEditorBounds(): Boolean =
    title.length <= 120 && body.length <= 12_000 && region.length <= 100 &&
        tags.size <= 20 && tags.all { it.length <= 40 } &&
        listOfNotNull(id, outingId, mapPlaceId, gearItemId, gearKitId, knowledgeArticleId,
            weatherObservationId, serverPostId).sumOf { it.length.toLong() } <= 4096L
