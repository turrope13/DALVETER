package ru.dikora.app.data.safety

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.dikora.app.MainActivity

/** Uses inexact, user-visible local alarms only; no exact-alarm access or location permission. */
class SafetyReminderScheduler(private val context: Context) {
    private val appContext = context.applicationContext

    fun runtimeNotificationPermissionGranted(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notificationsAllowed(): Boolean {
        if (!runtimeNotificationPermissionGranted()) return false
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return false
        val channel = (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        return true
    }

    internal fun reminderNotificationSettingsIntent(preferChannel: Boolean = true): Intent {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val onlyChannelBlocked = preferChannel && runtimeNotificationPermissionGranted() &&
            NotificationManagerCompat.from(appContext).areNotificationsEnabled() &&
            manager?.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        return Intent(if (onlyChannelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            .apply { if (onlyChannelBlocked) putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID) }
    }

    fun schedule(plan: SafetyPlan): SafetyReminderState =
        SafetyReminderReconciler.scheduleCurrent(plan,
            { SharedPreferencesSafetyStorage(appContext).load() }, ::scheduleUnsafe)

    internal fun scheduleFromReceiver(plan: SafetyPlan, admission: SafetyReceiverAdmission): SafetyReminderState =
        SafetyReminderReconciler.scheduleCurrentGuarded(plan,
            { SharedPreferencesSafetyStorage(appContext).load() },
            { scheduleChecked(it, stillReady = admission::stillReady) }, admission::stillReady)

    internal fun reconcileFromReceiver(admission: SafetyReceiverAdmission): SafetyReminderState =
        SafetyReminderReconciler.reconcileGuarded(emptyList(),
            { SharedPreferencesSafetyStorage(appContext).load() },
            { cancelChecked(it, stillReady = admission::stillReady) },
            { scheduleChecked(it, stillReady = admission::stillReady) }, admission::stillReady)

    /** The outer worker owns normal lease and recovery serialization; this acquires the scheduler
     * monitor before the actual storage read transaction. No reconciliation result leaves PENDING. */
    internal fun verifyCurrentRecoveryRequests(scope: SafetyCurrentRecoveryScope): SafetyCurrentReconciliationOutcome =
        SafetyReminderReconciler.verifyCurrentRecoveryRequests(scope) recovery@{
            if (!scope.stillReady()) return@recovery SafetyCurrentReconciliationOutcome.UNRESOLVED
            SharedPreferencesSafetyStorage(appContext).withStableRecoveryRead(scope) { snapshot, sameRaw ->
                fun currentGuard(): Boolean = scope.stillReady() && sameRaw() && scope.stillReady()
                verifyFreshCurrentRequests(snapshot.plans, ::currentGuard)
            }
        }

    internal fun resolveCurrentRecoveryRequests(
        scope: SafetyCurrentRecoveryScope,
        complete: (() -> Boolean) -> SafetyCurrentResolutionOutcome
    ): SafetyCurrentResolutionOutcome =
        SafetyReminderReconciler.resolveCurrentRecoveryRequests(scope) recovery@{
            if (!scope.stillReady()) return@recovery SafetyCurrentResolutionOutcome.UNRESOLVED
            SharedPreferencesSafetyStorage(appContext).withStableResolutionRead(scope) { snapshot, sameRaw ->
                fun currentGuard(): Boolean = scope.stillReady() && sameRaw() && scope.stillReady()
                resolveFreshCurrentRequests(snapshot.plans, ::currentGuard, sameRaw, complete)
            }
        }

    private fun resolveFreshCurrentRequests(
        plans: List<SafetyPlan>,
        currentGuard: () -> Boolean, sameRaw: () -> Boolean,
        complete: (() -> Boolean) -> SafetyCurrentResolutionOutcome
    ): SafetyCurrentResolutionOutcome {
        val unresolved = SafetyCurrentResolutionOutcome.UNRESOLVED
        // This call is private and constructs/verifies all per-plan evidence itself.
        if (verifyFreshCurrentRequests(plans, currentGuard) !=
            SafetyCurrentReconciliationOutcome.CURRENT_REQUESTS_VERIFIED) return unresolved
        val active = plans.any { it.status == SafetyPlanStatus.ACTIVE && (it.returnAt ?: 0L) > 0L }
        fun sameCurrentAndPermission(): Boolean = sameRaw() && (!active || (
            notificationsAllowed() &&
            (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.getNotificationChannel(CHANNEL_ID)?.importance?.let { it != NotificationManager.IMPORTANCE_NONE } == true
        )) && sameRaw()
        if (!currentGuard() || !sameCurrentAndPermission() || !currentGuard()) return unresolved
        if (!cancelGenericRecoveryNotice { currentGuard() && sameCurrentAndPermission() && currentGuard() } || !currentGuard() || !sameCurrentAndPermission() || !currentGuard())
            return unresolved
        return complete(::sameCurrentAndPermission)
    }

    private fun cancelGenericRecoveryNotice(stillReady: () -> Boolean): Boolean {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!stillReady()) return false
        manager.cancel(SafetyDeferredRecoveryNotice.TAG, SafetyDeferredRecoveryNotice.ID)
        return true
    }

    private data class RequestedAlarm(val kind: String, val at: Long, val deadline: Long)
    private enum class AlarmCancellation { ABSENT, CANCELLED }

    /** In-memory, private per-plan operation evidence; never returned or accepted as authority. */
    private class CurrentPlanEvidence(private val plan: SafetyPlan) {
        private val alarmCancellations = linkedMapOf<String, AlarmCancellation>()
        private val noticeCancellations = linkedSetOf<String>()
        private val requests = mutableListOf<RequestedAlarm>()
        private var expectedTimes: SafetyReminderTimes? = null

        fun alarmCancelled(kind: String, absent: Boolean) {
            check(alarmCancellations.put(kind, if (absent) AlarmCancellation.ABSENT else AlarmCancellation.CANCELLED) == null)
        }
        fun noticeCancelled(kind: String) { check(noticeCancellations.add(kind)) }
        fun expect(times: SafetyReminderTimes) { check(expectedTimes == null); expectedTimes = times }
        fun requested(kind: String, at: Long, deadline: Long) { requests.add(RequestedAlarm(kind, at, deadline)) }

        fun verified(state: SafetyReminderState): Boolean {
            if (alarmCancellations.keys != setOf(WARNING, DUE)) return false
            val deadline = plan.returnAt
            if (plan.status != SafetyPlanStatus.ACTIVE || deadline == null || deadline <= 0L)
                return state == SafetyReminderState.NO_ACTIVE_DEADLINE &&
                    noticeCancellations == setOf(WARNING, DUE) && expectedTimes == null && requests.isEmpty()
            val times = expectedTimes ?: return false
            val required = buildList {
                times.warningAt?.let { add(RequestedAlarm(WARNING, it, deadline)) }
                add(RequestedAlarm(DUE, times.dueAt, deadline))
            }
            return state == SafetyReminderState.SCHEDULED_INEXACTLY &&
                noticeCancellations.isEmpty() && requests == required
        }
    }

    private fun verifyFreshCurrentRequests(
        plans: List<SafetyPlan>, stillReady: () -> Boolean
    ): SafetyCurrentReconciliationOutcome {
        val unresolved = SafetyCurrentReconciliationOutcome.UNRESOLVED
        if (!stillReady() || !validSafetyReminderIdentities(plans)) return unresolved
        val hasActiveRequest = plans.any { it.status == SafetyPlanStatus.ACTIVE && (it.returnAt ?: 0L) > 0L }
        // Verify active notification gates and actual channel before cancelling ANY current plan.
        // An empty/inactive set has no active notification request to authorize.
        fun effectGuard(): Boolean = stillReady() &&
            (!hasActiveRequest || notificationsAllowed()) && stillReady()
        if (hasActiveRequest) {
            if (!effectGuard() || !ensureChannel(::effectGuard) || !effectGuard()) return unresolved
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return unresolved
            if (manager.getNotificationChannel(CHANNEL_ID)?.importance.let {
                    it == null || it == NotificationManager.IMPORTANCE_NONE }) return unresolved
        }
        val completed = linkedSetOf<String>()
        for (plan in plans) {
            if (!effectGuard()) return unresolved
            val evidence = CurrentPlanEvidence(plan)
            val state = scheduleChecked(plan, evidence, ::effectGuard)
            if (!evidence.verified(state) || !effectGuard() || !completed.add(plan.id)) return unresolved
        }
        if (completed != plans.map { it.id }.toSet() || !effectGuard()) return unresolved
        return SafetyCurrentReconciliationOutcome.CURRENT_REQUESTS_VERIFIED
    }

    private fun scheduleUnsafe(plan: SafetyPlan): SafetyReminderState = scheduleChecked(plan) { true }

    // Receiver/recovery callers supply a persisted-journal guard; ordinary behavior is unchanged.
    private fun scheduleChecked(
        plan: SafetyPlan, evidence: CurrentPlanEvidence? = null, stillReady: () -> Boolean
    ): SafetyReminderState {
        if (plan.id.isBlank() || !stillReady()) return SafetyReminderState.SYSTEM_UNAVAILABLE
        try {
            if (plan.status != SafetyPlanStatus.ACTIVE || plan.returnAt == null || plan.returnAt <= 0L) {
                if (!cancelChecked(plan.id, evidence, stillReady)) return SafetyReminderState.SYSTEM_UNAVAILABLE
                return SafetyReminderState.NO_ACTIVE_DEADLINE
            }
            if (!cancelAlarms(plan.id, evidence, stillReady)) return SafetyReminderState.SYSTEM_UNAVAILABLE
        } catch (_: Exception) {
            return SafetyReminderState.SYSTEM_UNAVAILABLE
        }
        return try {
            if (!stillReady()) return SafetyReminderState.SYSTEM_UNAVAILABLE
            if (!notificationsAllowed()) return SafetyReminderState.PERMISSION_REQUIRED
            if (!ensureChannel(stillReady)) return SafetyReminderState.SYSTEM_UNAVAILABLE
            val now = System.currentTimeMillis()
            val times = safetyReminderTimes(plan, now) ?: return SafetyReminderState.SYSTEM_UNAVAILABLE
            evidence?.expect(times)
            times.warningAt?.let {
                if (!scheduleAlarm(plan.id, WARNING, it, plan.returnAt, evidence, stillReady))
                    return SafetyReminderState.SYSTEM_UNAVAILABLE
            }
            if (!scheduleAlarm(plan.id, DUE, times.dueAt, plan.returnAt, evidence, stillReady))
                return SafetyReminderState.SYSTEM_UNAVAILABLE
            SafetyReminderState.SCHEDULED_INEXACTLY
        } catch (_: Exception) {
            // Existing partial-pair cleanup is safe only while receiver admission is still confirmed.
            if (stillReady()) runCatching { cancelChecked(plan.id, stillReady = stillReady) }
            SafetyReminderState.SYSTEM_UNAVAILABLE
        }
    }

    fun cancel(planId: String) = SafetyReminderReconciler.mutate(
        { error("Запись временно заблокирована.") }
    ) { cancelUnsafe(planId) }

    private fun cancelUnsafe(planId: String) { cancelChecked(planId) { true } }

    private fun cancelChecked(
        planId: String, evidence: CurrentPlanEvidence? = null, stillReady: () -> Boolean
    ): Boolean {
        var complete = false
        try {
            complete = cancelAlarms(planId, evidence, stillReady)
        } finally {
            if (stillReady()) {
                val notifications = NotificationManagerCompat.from(appContext)
                for (kind in listOf(WARNING, DUE)) {
                    if (!stillReady()) {
                        complete = false
                        break
                    }
                    notifications.cancel("safety:$planId:$kind", 0)
                    evidence?.noticeCancelled(kind)
                }
            } else complete = false
        }
        return complete
    }

    private fun cancelAlarms(
        planId: String, evidence: CurrentPlanEvidence?, stillReady: () -> Boolean
    ): Boolean {
        if (!stillReady()) return false
        val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: error("Будильник Android недоступен")
        for (kind in listOf(WARNING, DUE)) {
            if (!stillReady()) return false
            val pending = reminderPendingIntent(appContext, planId, kind, 0L, PendingIntent.FLAG_NO_CREATE)
            if (pending == null) {
                evidence?.alarmCancelled(kind, absent = true)
                continue
            }
            if (!stillReady()) return false
            manager.cancel(pending)
            if (!stillReady()) return false
            pending.cancel()
            evidence?.alarmCancelled(kind, absent = false)
        }
        return true
    }

    /** Report failures across every plan, not just the last scheduled alarm. */
    fun scheduleAll(plans: List<SafetyPlan>): SafetyReminderState =
        reconcile(plans)

    /** Re-read the current durable plan set inside the scheduler lock. */
    fun reconcile(previous: List<SafetyPlan>, load: () -> SafetyLoadResult = {
        SharedPreferencesSafetyStorage(appContext).load()
    }): SafetyReminderState = SafetyReminderReconciler.reconcile(previous, load, ::cancelUnsafe, ::scheduleUnsafe)

    private fun scheduleAlarm(
        planId: String, kind: String, at: Long, deadline: Long,
        evidence: CurrentPlanEvidence?, stillReady: () -> Boolean
    ): Boolean {
        if (!stillReady()) return false
        val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: error("Будильник Android недоступен")
        if (!stillReady()) return false
        val pending = reminderPendingIntent(appContext, planId, kind, deadline, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: error("Не удалось создать локальное напоминание")
        if (!stillReady()) return false
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        evidence?.requested(kind, at, deadline)
        return true
    }

    private fun ensureChannel(stillReady: () -> Boolean): Boolean {
        if (!stillReady()) return false
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            if (!stillReady()) return false
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Контроль возвращения", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Локальные напоминания о времени возвращения из поездки"
            })
        }
        return true
    }

    companion object {
        const val CHANNEL_ID = "safety_return_check"
        const val EXTRA_PLAN_ID = "safety_plan_id"
        const val EXTRA_KIND = "safety_reminder_kind"
        const val EXTRA_DEADLINE = "safety_reminder_deadline"
        const val WARNING = "approaching"
        const val DUE = "return_due"

        private fun reminderPendingIntent(context: Context, planId: String, kind: String, deadline: Long, flag: Int): PendingIntent? {
            val intent = Intent(context, SafetyReminderReceiver::class.java).apply {
                action = "ru.dikora.app.SAFETY_REMINDER"
                data = Uri.parse("dikora-safety://reminder/${Uri.encode(planId)}/$kind")
                putExtra(EXTRA_PLAN_ID, planId)
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_DEADLINE, deadline)
            }
            return PendingIntent.getBroadcast(context, 0, intent, flag or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}



class SafetyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread {
            try {
                val planId = intent?.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) ?: return@Thread
                val kind = intent.getStringExtra(SafetyReminderScheduler.EXTRA_KIND) ?: return@Thread
                if (intent.action != "ru.dikora.app.SAFETY_REMINDER" ||
                    kind !in setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) return@Thread
                val scheduledDeadline = intent.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L)
                if (planId.isBlank() || scheduledDeadline <= 0L) return@Thread
                SafetyReceiverAdmission.run(context) admitted@{ admission ->
                    if (!admission.stillReady()) return@admitted
                    val loaded = SharedPreferencesSafetyStorage(context).load()
                    if (!admission.stillReady()) return@admitted
                    val snapshot = (loaded as? SafetyLoadResult.Success)?.snapshot ?: return@admitted
                    val plan = snapshot.plans.singleOrNull { it.id == planId } ?: return@admitted
                    when (safetyAlarmDecision(plan, scheduledDeadline, kind == SafetyReminderScheduler.WARNING, System.currentTimeMillis())) {
                        SafetyAlarmDecision.IGNORE -> return@admitted
                        SafetyAlarmDecision.RESCHEDULE -> {
                            SafetyReminderScheduler(context).scheduleFromReceiver(plan, admission)
                            return@admitted
                        }
                        SafetyAlarmDecision.DELIVER -> Unit
                    }
                    val scheduler = SafetyReminderScheduler(context)
                    if (!scheduler.notificationsAllowed()) return@admitted
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) return@admitted
                    try {
                        // Prevent a notification being posted after a reconciliation has
                        // already cancelled the obsolete deadline's alarms and notices.
                        SafetyReminderReconciler.deliverCurrentGuarded(
                            plan, kind == SafetyReminderScheduler.WARNING, System::currentTimeMillis,
                            { SharedPreferencesSafetyStorage(context).load() }, admission::stillReady
                        ) {
                            // Do not create plan-specific OS objects until the final guarded load.
                            if (!scheduler.notificationsAllowed()) return@deliverCurrentGuarded
                            val notificationManager = NotificationManagerCompat.from(context)
                            val openIntent = Intent(context, MainActivity::class.java).apply {
                                data = Uri.parse("dikora-safety://open/${Uri.encode(planId)}")
                            }
                            if (!admission.stillReady()) return@deliverCurrentGuarded
                            val content = PendingIntent.getActivity(context, planId.hashCode(), openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                            val title = if (kind == SafetyReminderScheduler.WARNING) "Скоро контрольное время" else "Проверь возвращение"
                            val notification = NotificationCompat.Builder(context, SafetyReminderScheduler.CHANNEL_ID)
                                .setSmallIcon(android.R.drawable.ic_dialog_info)
                                .setContentTitle(title)
                                .setContentText("Открой DALVETER SAFETY и проверь план поездки.")
                                .setStyle(NotificationCompat.BigTextStyle().bigText("Открой DALVETER SAFETY, свяжись с доверенным лицом при необходимости и обнови состояние плана."))
                                .setContentIntent(content)
                                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                                .setAutoCancel(true)
                                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                                .build()
                            if (!admission.stillReady() || !scheduler.notificationsAllowed()) return@deliverCurrentGuarded
                            if (kind == SafetyReminderScheduler.DUE)
                                notificationManager.cancel("safety:$planId:${SafetyReminderScheduler.WARNING}", 0)
                            if (!admission.stillReady() || !scheduler.notificationsAllowed()) return@deliverCurrentGuarded
                            notificationManager.notify("safety:$planId:$kind", 0, notification)
                        }
                    } catch (_: SecurityException) {
                        // Permission can be revoked after the check above.
                    } catch (_: Exception) {
                        // A failed reminder must not crash the receiver.
                    }
                }
            } catch (_: Exception) {
                // Android service or storage failure must not crash the broadcast receiver.
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class SafetyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED && intent?.action != "android.intent.action.MY_PACKAGE_REPLACED") return
        val pending = goAsync()
        Thread {
            try {
                SafetyReceiverAdmission.run(context) { admission ->
                    SafetyReminderScheduler(context).reconcileFromReceiver(admission)
                }
            } catch (_: Exception) {
                // Android service or storage failure must not crash the broadcast receiver.
            } finally {
                pending.finish()
            }
        }.start()
    }
}
