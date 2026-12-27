package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID

/** Ephemeral observation only; never a durable receipt, delivery confirmation or resolution. */
internal enum class SafetyCurrentReconciliationOutcome { UNRESOLVED, CURRENT_REQUESTS_VERIFIED }

/** Unused Phase4B1 deny-default contract. No caller plan/payload, OS effect or marker write. */
internal class SafetyDeferredCurrentPlanReconciler(context: Context) {
    @Suppress("UNUSED_PARAMETER")
    fun attempt(expectedGeneration: UUID): SafetyCurrentReconciliationOutcome =
        SafetyCurrentReconciliationOutcome.UNRESOLVED
}
