package ru.dikora.app.data.safety

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.util.concurrent.CancellationException
import ru.dikora.app.MainActivity

/** REQUESTED means platform request returned; never proves delivery. */
internal enum class SafetyRecoveryNoticeOutcome { REQUESTED, COALESCED, UNRESOLVED }

/** Isolated generic recovery notice only; no receiver, plan data or resolution capability. */
internal class SafetyDeferredRecoveryNotice(
    context: Context,
    // Narrow test seam: only the fixed recovery notification request, never alarm or marker writes.
    private val requestPlatformNotice: (NotificationManager, Notification) -> Unit = { manager, notification ->
        manager.notify(TAG, ID, notification)
    }
) {
    private val appContext = context.applicationContext

    fun request(): SafetyRecoveryNoticeOutcome = synchronized(SafetyDeferredRecoverySerialization.lock) {
        requestSerialized()
    }

    private fun requestSerialized(): SafetyRecoveryNoticeOutcome {
        try {
            val store = SafetyDeferredMarkerStore(appContext)
            val candidate = store.noticeCandidate() ?: return SafetyRecoveryNoticeOutcome.UNRESOLVED
            if (candidate.requested) return SafetyRecoveryNoticeOutcome.COALESCED
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return SafetyRecoveryNoticeOutcome.UNRESOLVED
            if (!allowed(manager)) return SafetyRecoveryNoticeOutcome.UNRESOLVED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (manager.getNotificationChannel(CHANNEL_ID) == null)
                    manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, TITLE, NotificationManager.IMPORTANCE_DEFAULT))
                if (manager.getNotificationChannel(CHANNEL_ID)?.importance == null ||
                    manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE)
                    return SafetyRecoveryNoticeOutcome.UNRESOLVED
            }
            if (!allowed(manager)) return SafetyRecoveryNoticeOutcome.UNRESOLVED

            val intent = Intent(appContext, MainActivity::class.java)
            val content = PendingIntent.getActivity(appContext, ID, intent, PendingIntent.FLAG_IMMUTABLE)
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                Notification.Builder(appContext, CHANNEL_ID) else Notification.Builder(appContext)
            val notification = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(TITLE).setContentText(TEXT).setContentIntent(content)
                .setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true).setOnlyAlertOnce(true).build()

            when (store.claimNoticeRequest(candidate.generation)) {
                SafetyDeferredMarkerStore.NoticeClaim.COALESCED -> return SafetyRecoveryNoticeOutcome.COALESCED
                SafetyDeferredMarkerStore.NoticeClaim.UNRESOLVED -> return SafetyRecoveryNoticeOutcome.UNRESOLVED
                SafetyDeferredMarkerStore.NoticeClaim.CLAIMED -> Unit
            }
            // Persisted REQUESTED denotes an attempt, not delivery. A failure from here on
            // leaves the generation pending and coalesced; never replay a potentially posted notice.
            if (store.noticeCandidate() != candidate.copy(requested = true) || !allowed(manager))
                return SafetyRecoveryNoticeOutcome.UNRESOLVED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                manager.getNotificationChannel(CHANNEL_ID)?.importance.let {
                    it == null || it == NotificationManager.IMPORTANCE_NONE
                }) return SafetyRecoveryNoticeOutcome.UNRESOLVED
            requestPlatformNotice(manager, notification)
            return SafetyRecoveryNoticeOutcome.REQUESTED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return SafetyRecoveryNoticeOutcome.UNRESOLVED
        }
    }

    private fun allowed(manager: NotificationManager): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            manager.areNotificationsEnabled()

    companion object {
        const val CHANNEL_ID = "safety_recovery_status_v1"
        const val TAG = "safety_recovery_status"
        const val ID = 1
        const val TITLE = "Напоминания не подтверждены"
        const val TEXT = "Не удалось проверить данные напоминаний. Откройте DALVETER для проверки."
    }
}
