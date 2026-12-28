package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID

/** UNCONFIRMED is not success; resolved describes recorded logical reconciliation, never delivery. */
internal enum class SafetyCurrentResolutionOutcome { UNRESOLVED, UNCONFIRMED, RESOLUTION_CONFIRMED }

/** Unused explicit recovery worker; generation selects work, never grants authority. */
internal class SafetyDeferredCurrentPlanResolution(context: Context) {
    private val app = context.applicationContext
    fun attempt(expectedGeneration: UUID): SafetyCurrentResolutionOutcome =
        SafetyCurrentRecoveryScope.resolve(app, expectedGeneration)
}
