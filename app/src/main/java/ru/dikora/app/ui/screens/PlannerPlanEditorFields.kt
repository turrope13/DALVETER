package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType

internal class PlannerPlanEditorFields(
    val title: MutableState<String>,
    val type: MutableState<PlannerTripType>,
    val startsAt: MutableState<Long>,
    val durationMinutes: MutableState<String>,
    val placeId: MutableState<String?>,
    val notes: MutableState<String>,
    val goals: MutableState<String>,
    val status: MutableState<PlannerStatus>,
    val selectedKitIds: MutableState<List<String>>,
    val selectedTemplate: MutableState<ExpeditionTemplate?>
)

@Composable
internal fun rememberPlannerPlanEditorFields(
    initial: PlannerPlan?,
    initialStatus: PlannerStatus,
    draftScope: String = plannerDraftScopeKey(initial?.id, "local")
): PlannerPlanEditorFields {
    return PlannerPlanEditorFields(
        title = rememberScopedPlannerDraftValue(draftScope) { (initial?.title.orEmpty() },
        type = rememberScopedPlannerDraftValue(draftScope) { (initial?.type ?: PlannerTripType.FISHING },
        startsAt = rememberScopedPlannerDraftValue(draftScope) { (initial?.startsAt ?: System.currentTimeMillis() },
        durationMinutes = rememberScopedPlannerDraftValue(draftScope) { ((initial?.durationMinutes ?: 240).toString() },
        placeId = rememberScopedPlannerDraftValue(draftScope) { (initial?.placeId },
        notes = rememberScopedPlannerDraftValue(draftScope) { (initial?.notes.orEmpty() },
        goals = rememberScopedPlannerDraftValue(draftScope) { (initial?.goals.orEmpty() },
        status = rememberScopedPlannerDraftValue(draftScope) { (initialStatus },
        selectedKitIds = rememberScopedPlannerDraftValue(draftScope) { <List<String>>(ArrayList(initial?.gearKitIds.orEmpty()) },
        selectedTemplate = rememberScopedPlannerDraftValue(draftScope) { <ExpeditionTemplate?>(null }
    )
}

/** Save the scope alongside the existing value; rememberSaveable inputs alone do not
 * validate a value delivered by the registry after recreation. */
@Composable
internal inline fun <reified T> rememberScopedPlannerDraftValue(
    scope: String,
    crossinline initial: () -> T
): MutableState<T> = rememberSaveable(scope, saver = listSaver<MutableState<T>, Any?>(
    save = { plannerDraftStateEnvelope(scope, it.value) },
    restore = { envelope ->
        if (plannerDraftStateMatches(scope, envelope)) {
            val restored = envelope[1]
            if (restored is T) mutableStateOf(restored) else null
        } else null
    }
)) { mutableStateOf(initial()) }
