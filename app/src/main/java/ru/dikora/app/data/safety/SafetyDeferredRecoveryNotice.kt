package ru.dikora.app.data.safety

import android.content.Context

/** Phase2 deny-default contract; no receiver, plan data or resolution capability. */
internal enum class SafetyRecoveryNoticeOutcome { REQUESTED, COALESCED, UNRESOLVED }

internal class SafetyDeferredRecoveryNotice(context: Context) {
    // Genuine durable marker and platform settings will be checked by the next isolated phase.
    @Suppress("UNUSED_PARAMETER")
    fun request(): SafetyRecoveryNoticeOutcome = SafetyRecoveryNoticeOutcome.UNRESOLVED

    companion object {
        const val CHANNEL_ID = "safety_recovery_status_v1"
        const val TAG = "safety_recovery_status"
        const val ID = 1
        const val TITLE = "Напоминания не подтверждены"
        const val TEXT = "Не удалось проверить данные напоминаний. Откройте DALVETER для проверки."
    }
}
