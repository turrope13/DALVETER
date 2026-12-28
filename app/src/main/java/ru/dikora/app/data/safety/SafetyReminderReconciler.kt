package ru.dikora.app.data.safety

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.util.concurrent.CancellationException

/** Serializes local alarm registration and cancellation across scheduler instances.
 * Receiver-only guarded variants recheck the persisted startup journal while the monitor is held. */
internal object SafetyReminderReconciler {
    private val lock = Any()

    /** The recovery worker owns the outer normal lease and recovery serialization. */
    internal fun verifyCurrentRecoveryRequests(
        scope: SafetyCurrentRecoveryScope,
        block: () -> SafetyCurrentReconciliationOutcome
    ): SafetyCurrentReconciliationOutcome = synchronized(lock) {
        if (!scope.stillReady()) SafetyCurrentReconciliationOutcome.UNRESOLVED else block()
    }

    internal fun resolveCurrentRecoveryRequests(
        scope: SafetyCurrentRecoveryScope,
        block: () -> SafetyCurrentResolutionOutcome
    ): SafetyCurrentResolutionOutcome = synchronized(lock) {
        if (!scope.stillReady()) SafetyCurrentResolutionOutcome.UNRESOLVED else block()
    }

    fun <T> mutate(rejected: () -> T, block: () -> T): T =
        withRestoreDocumentWrite(rejected) { synchronized(lock) { block() } }

    fun reconcile(
        previous: List<SafetyPlan>,
        load: () -> SafetyLoadResult,
        cancel: (String) -> Unit,
        schedule: (SafetyPlan) -> SafetyReminderState
    ): SafetyReminderState = reconcileGuarded(previous, load, cancel, schedule) { true }

    internal fun reconcileGuarded(
        previous: List<SafetyPlan>,
        load: () -> SafetyLoadResult,
        cancel: (String) -> Unit,
        schedule: (SafetyPlan) -> SafetyReminderState,
        stillReady: () -> Boolean
    ): SafetyReminderState = mutate({ SafetyReminderState.SYSTEM_UNAVAILABLE }) {
        if (!stillReady()) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        val current = readPlans(load)
        if (!stillReady() || current == null) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        val states = mutableListOf<SafetyReminderState>()
        for (id in obsoleteSafetyReminderIds(previous, current)) {
            if (id.isBlank()) continue
            if (!stillReady()) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
            try {
                cancel(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                states.add(SafetyReminderState.SYSTEM_UNAVAILABLE)
            }
        }
        for (plan in current) {
            if (!stillReady()) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
            states.add(scheduleSafely(plan, schedule))
        }
        summarizeSafetyReminderStates(states)
    }

    /** A receiver may be working from an obsolete deadline; do not replace newer alarms. */
    fun scheduleCurrent(
        expected: SafetyPlan,
        load: () -> SafetyLoadResult,
        schedule: (SafetyPlan) -> SafetyReminderState
    ): SafetyReminderState = scheduleCurrentGuarded(expected, load, schedule) { true }

    internal fun scheduleCurrentGuarded(
        expected: SafetyPlan,
        load: () -> SafetyLoadResult,
        schedule: (SafetyPlan) -> SafetyReminderState,
        stillReady: () -> Boolean
    ): SafetyReminderState = mutate({ SafetyReminderState.SYSTEM_UNAVAILABLE }) {
        if (!stillReady()) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        val current = readPlans(load)?.singleOrNull { it.id == expected.id }
        if (!stillReady() || current == null) return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        if (current.returnAt != expected.returnAt || current.status != expected.status)
            return@mutate SafetyReminderState.SYSTEM_UNAVAILABLE
        scheduleSafely(current, schedule)
    }

    /** Serialize the final durable-state check and notification with alarm reconciliation.
     * Receiver callers own an outer normal lease and pass their startup recheck.
     * Ordinary internal callers retain the original behavior. */
    fun deliverCurrent(
        expected: SafetyPlan, warning: Boolean, clock: () -> Long,
        load: () -> SafetyLoadResult, deliver: () -> Unit
    ): Boolean = deliverCurrentGuarded(expected, warning, clock, load, { true }, deliver)

    internal fun deliverCurrentGuarded(
        expected: SafetyPlan, warning: Boolean, clock: () -> Long,
        load: () -> SafetyLoadResult, stillReady: () -> Boolean, deliver: () -> Unit
    ): Boolean = synchronized(lock) {
        if (!stillReady()) return@synchronized false
        val deadline = expected.returnAt ?: return@synchronized false
        val current = readPlans(load)?.singleOrNull { it.id == expected.id }
        if (!stillReady() || current == null) return@synchronized false
        if (safetyAlarmDecision(current, deadline, warning, clock()) != SafetyAlarmDecision.DELIVER)
            return@synchronized false
        if (!stillReady()) return@synchronized false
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
