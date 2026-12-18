package ru.dikora.app.data.safety

internal const val SAFETY_WARNING_WINDOW_MILLIS = 30 * 60 * 1000L

/** A partial scheduling failure must remain visible regardless of plan ordering. */
internal fun summarizeSafetyReminderStates(states: List<SafetyReminderState>): SafetyReminderState = when {
    SafetyReminderState.SYSTEM_UNAVAILABLE in states -> SafetyReminderState.SYSTEM_UNAVAILABLE
    SafetyReminderState.PERMISSION_REQUIRED in states -> SafetyReminderState.PERMISSION_REQUIRED
    SafetyReminderState.SCHEDULED_INEXACTLY in states -> SafetyReminderState.SCHEDULED_INEXACTLY
    else -> SafetyReminderState.NO_ACTIVE_DEADLINE
}

/** Only uniquely identified plans can own an Android pending intent. */
internal fun validSafetyReminderIdentities(plans: List<SafetyPlan>): Boolean =
    plans.all { it.id.isNotBlank() } && plans.map { it.id }.toSet().size == plans.size

/** Invalidate old alarms and visible notices when a saved deadline or status changes. */
internal fun obsoleteSafetyReminderIds(previous: List<SafetyPlan>, current: List<SafetyPlan>): Set<String> {
    val byId = current.groupBy { it.id }
    return previous.filter { old ->
        val fresh = byId[old.id]?.singleOrNull()
        fresh == null || fresh.returnAt != old.returnAt || fresh.status != old.status
    }.mapTo(linkedSetOf()) { it.id }
}

internal enum class SafetyAlarmDecision { IGNORE, RESCHEDULE, DELIVER }

/** Never deliver an obsolete alarm or a warning before its actual time window. */
internal fun safetyAlarmDecision(plan: SafetyPlan, scheduledDeadline: Long, warning: Boolean, now: Long): SafetyAlarmDecision {
    if (plan.id.isBlank() || scheduledDeadline <= 0L || plan.returnAt != scheduledDeadline) return SafetyAlarmDecision.IGNORE
    return when (classifySafetyDeadline(plan, now)) {
        SafetyDeadlineStatus.INACTIVE, SafetyDeadlineStatus.NOT_SET -> SafetyAlarmDecision.IGNORE
        SafetyDeadlineStatus.UPCOMING -> SafetyAlarmDecision.RESCHEDULE
        SafetyDeadlineStatus.APPROACHING -> if (warning) SafetyAlarmDecision.DELIVER else SafetyAlarmDecision.RESCHEDULE
        SafetyDeadlineStatus.DUE_OR_OVERDUE -> if (warning) SafetyAlarmDecision.IGNORE else SafetyAlarmDecision.DELIVER
    }
}

/** Rounded-up remaining minutes, without overflowing on unusual clock values. */
internal fun safetyRemainingMinutes(plan: SafetyPlan, now: Long): Long? {
    if (plan.status != SafetyPlanStatus.ACTIVE) return null
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return null
    if (deadline <= now) return 0L
    // The positive difference can exceed Long.MAX_VALUE, but fits in ULong.
    val remaining = deadline.toULong() - now.toULong()
    return ((remaining - 1uL) / 60_000uL + 1uL).toLong()
}

enum class SafetyDeadlineStatus {
    INACTIVE, NOT_SET, UPCOMING, APPROACHING, DUE_OR_OVERDUE
}

/** A local time comparison only; never infers an emergency or confirms someone's safety. */
fun classifySafetyDeadline(plan: SafetyPlan, now: Long): SafetyDeadlineStatus {
    if (plan.status != SafetyPlanStatus.ACTIVE) return SafetyDeadlineStatus.INACTIVE
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return SafetyDeadlineStatus.NOT_SET
    return when {
        deadline <= now -> SafetyDeadlineStatus.DUE_OR_OVERDUE
        now >= deadline - SAFETY_WARNING_WINDOW_MILLIS -> SafetyDeadlineStatus.APPROACHING
        else -> SafetyDeadlineStatus.UPCOMING
    }
}

fun overdueSafetyPlans(snapshot: SafetySnapshot, now: Long): List<SafetyPlan> =
    snapshot.plans.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
        .filter { it.id.isNotBlank() && classifySafetyDeadline(it, now) == SafetyDeadlineStatus.DUE_OR_OVERDUE }
        .sortedBy { it.returnAt }

/** Inexact alarm targets; if the warning window is already open, request a near-term
 * warning only when it can precede the deadline. No promise of Android delivery. */
internal data class SafetyReminderTimes(val warningAt: Long?, val dueAt: Long)
internal fun safetyReminderTimes(plan: SafetyPlan, now: Long): SafetyReminderTimes? {
    if (plan.id.isBlank() || plan.status != SafetyPlanStatus.ACTIVE ||
        now <= 0L || now > Long.MAX_VALUE - 1_000L) return null
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return null
    val earliest = now + 1_000L
    val warning = maxOf(deadline - SAFETY_WARNING_WINDOW_MILLIS, earliest)
        .takeIf { it < deadline }
    return SafetyReminderTimes(warning, maxOf(deadline, earliest))
}

/** Field Mode copy only; never claims GPS tracking or an emergency. */
internal fun safetyFieldDeadlineNotice(plan: SafetyPlan, now: Long): String? = when (classifySafetyDeadline(plan, now)) {
    SafetyDeadlineStatus.DUE_OR_OVERDUE ->
        "Контрольное время наступило. Это локальная отметка, не сигнал бедствия."
    SafetyDeadlineStatus.APPROACHING -> {
        val minutes = safetyRemainingMinutes(plan, now)
        if (minutes != null && minutes > 0L) "До контрольного времени не более $minutes мин."
        else "Контрольное время близко."
    }
    SafetyDeadlineStatus.NOT_SET -> "Контрольное время не задано."
    else -> null
}
