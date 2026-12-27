package ru.dikora.app.data.safety

import android.content.Context

/** Coarse read-only UI model. No state confirms delivery, authorizes work or enables restore. */
internal enum class SafetyRecoveryProjectionState {
    CHECKING, NO_RECORDED_INCIDENT, PENDING, AMBIGUOUS, RESOLVED_RECORD
}

/** Unused Phase4D1 deny-default contract; no plan access, writes, worker or notice request. */
internal class SafetyRecoveryProjection(context: Context) {
    fun observe(): SafetyRecoveryProjectionState = SafetyRecoveryProjectionState.AMBIGUOUS
}
