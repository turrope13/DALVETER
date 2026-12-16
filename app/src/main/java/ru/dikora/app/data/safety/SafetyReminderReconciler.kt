package ru.dikora.app.data.safety

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.util.concurrent.CancellationException

/** Serializes local alarm registration and cancellation across scheduler instances.
 * Actual alarm delivery is deliberately not gated by restore admission. */
internal object SafetyReminderReconciler {
    private val lock = Any()

    fun <T> mutate(rejected: () -> T, block: () -> T): T =
        withRestoreDocumentWrite(rejected) { synchronized(lock) { block() } }

    fun reconcile(
        previous: List<SafetyPlan>,
        load: () -> SafetyLoadResult,
        cancel: (String) -> Unit,
        schedule: (SafetyPlan) -> SafetyReminderState
    ): SafetyReminderState = mutate({ SafetyReminderState.SYSTEM_UNAVAILABLE }) {
        val current = readPlans(load) ?: return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        val states = mutableListOf<SafetyReminderState>()
        for (id in obsoleteSafetyReminderIds(previous, current)) {
            if (id.isBlank()) continue
            try {
                cancel(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                states.add(SafetyReminderState.SYSTEM_UNAVAILABLE)
            }
        }
        for (plan in current) states.add(scheduleSafely(plan, schedule))
        summarizeSafetyReminderStates(states)
    }

    /** A receiver may be working from an obsolete deadline; do not replace newer alarms. */
    fun scheduleCurrent(
        expected: SafetyPlan,
        load: () -> SafetyLoadResult,
        schedule: (SafetyPlan) -> SafetyReminderState
    ): SafetyReminderState = mutate({ SafetyReminderState.SYSTEM_UNAVAILABLE }) {
        val current = readPlans(load)?.singleOrNull { it.id == expected.id }
            ?: return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        if (current.returnAt != expected.returnAt || current.status != expected.status)
            return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        scheduleSafely(current, schedule)
    }

    /** Serialize the final durable-state check and notification with alarm reconciliation.
     * This is read-only with respect to documents, so restore admission is not acquired.
     * A subsequent successful reconciliation can remove an already delivered obsolete notice. */
    fun deliverCurrent(
        expected: SafetyPlan, warning: Boolean, clock: () -> Long,
        load: () -> SafetyLoadResult, deliver: () -> Unit
    ): Boolean = synchronized(lock) {
        val deadline = expected.returnAt ?: return@synchronized false
        val current = readPlans(load)?.singleOrNull { it.id == expected.id }
            ?: return@synchronized false
        if (safetyAlarmDecision(current, deadline, warning, clock()) != SafetyAlarmDecision.DELIVER)
            return@synchronized false
        deliver()
        true
    }

    private fun readPlans(load: () -> SafetyLoadResult): List<SafetyPlan>? = try {
        (load() as? SafetyLoadResult.Success)?.snapshot?.plans?.toList()
            ?.takeIf(::validSafetyReminderIdentities)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun scheduleSafely(plan: SafetyPlan, schedule: (SafetyPlan) -> SafetyReminderState): SafetyReminderState = try {
        schedule(plan)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        SafetyReminderState.SYSTEM_UNAVAILABLE
    }
}
