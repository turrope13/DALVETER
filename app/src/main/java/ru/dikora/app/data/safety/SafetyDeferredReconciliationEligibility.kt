package ru.dikora.app.data.safety

import android.content.Context
import java.util.UUID

/** Read-only observation. This is not a receipt, authority, reconciliation or marker resolution. */
internal enum class SafetyReconciliationEligibility { UNRESOLVED, ELIGIBLE_FOR_FRESH_RECONCILIATION }

/** Phase4A deny-default contract; unused by production and incapable of changing any data. */
internal class SafetyDeferredReconciliationEligibility(context: Context) {
    @Suppress("UNUSED_PARAMETER")
    fun assess(expectedGeneration: UUID): SafetyReconciliationEligibility =
        SafetyReconciliationEligibility.UNRESOLVED
}
