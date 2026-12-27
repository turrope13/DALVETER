package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID

/** UNCONFIRMED is not success; resolved describes recorded logical reconciliation, never delivery. */
internal enum class SafetyCurrentResolutionOutcome { UNRESOLVED, UNCONFIRMED, RESOLUTION_CONFIRMED }

/** Unused Phase4C1 deny-default contract. No caller receipt, plan payload, marker write or clear. */
internal class SafetyDeferredCurrentPlanResolution(context: Context) {
    @Suppress("UNUSED_PARAMETER")
    fun attempt(expectedGeneration: UUID): SafetyCurrentResolutionOutcome =
        SafetyCurrentResolutionOutcome.UNRESOLVED
}
