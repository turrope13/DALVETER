package ru.dikora.app.data.safety

import android.content.Context

/** Coarse read-only UI model. No state confirms delivery, authorizes work or enables restore. */
internal enum class SafetyRecoveryProjectionState {
    CHECKING, NO_RECORDED_INCIDENT, PENDING, AMBIGUOUS, RESOLVED_RECORD
}

/** Unused read-only product observation; no plan access, writes, worker or notice request. */
internal class SafetyRecoveryProjection(context: Context) {
    private val markerStore = SafetyDeferredMarkerStore(context)

    fun observe(): SafetyRecoveryProjectionState = markerStore.projectRecoveryStatus()

    /** Internal coherent presentation producer; correlation never authorizes a worker/action. */
    internal fun observeForHolder(): SafetyRecoveryRefreshObservation =
        markerStore.projectRecoveryObservation()
}
