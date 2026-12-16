package ru.dikora.app.data.safety

import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    val barrier = LocalRestoreWriteBarrier.instance
    val plan = SafetyPlan(id = "a", title = "Выезд", type = SafetyTripType.HIKE, returnAt = 10_000L)
    val changed = plan.copy(returnAt = 20_000L)
    val other = plan.copy(id = "b")
    val actions = mutableListOf<String>()
    fun snapshot(vararg plans: SafetyPlan) = SafetyLoadResult.Success(SafetySnapshot(plans = plans.toList()))
    fun cancel(id: String) { actions.add("cancel:$id") }
    fun schedule(p: SafetyPlan): SafetyReminderState {
        actions.add("schedule:${p.id}:${p.returnAt}")
        return SafetyReminderState.SCHEDULED_INEXACTLY
    }
    fun reconcile(previous: List<SafetyPlan>, load: () -> SafetyLoadResult) =
        SafetyReminderReconciler.reconcile(previous, load, ::cancel, ::schedule)
    test("fresh plan set replaces obsolete deadline and removed ID") {
        actions.clear()
        check(reconcile(listOf(plan, other)) { snapshot(changed) } == SafetyReminderState.SCHEDULED_INEXACTLY)
        check(actions == listOf("cancel:a", "cancel:b", "schedule:a:20000"))
    }
    test("corrupt or ambiguous snapshot changes no alarms") {
        actions.clear()
        check(reconcile(listOf(plan)) { SafetyLoadResult.Failure("bad") } == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(reconcile(listOf(plan)) { snapshot(plan, changed) } == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(reconcile(listOf(plan)) { snapshot(plan.copy(id = "")) } == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(actions.isEmpty())
    }
    test("stale receiver cannot replace updated or removed plan") {
        actions.clear()
        check(SafetyReminderReconciler.scheduleCurrent(plan, { snapshot(changed) }, ::schedule) == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(SafetyReminderReconciler.scheduleCurrent(plan, { snapshot() }, ::schedule) == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(actions.isEmpty())
        check(SafetyReminderReconciler.scheduleCurrent(plan, { snapshot(plan.copy(title = "Новое")) }, ::schedule) == SafetyReminderState.SCHEDULED_INEXACTLY)
        check(actions == listOf("schedule:a:10000"))
    }
    test("partial cancellation or registration failure remains visible") {
        actions.clear()
        val state = SafetyReminderReconciler.reconcile(listOf(plan), { snapshot(changed, other) },
            { error("cancel failure") }, { if (it.id == "a") error("schedule failure") else schedule(it) })
        check(state == SafetyReminderState.SYSTEM_UNAVAILABLE)
        check(actions == listOf("schedule:b:10000"))
    }
    test("exclusive restore rejects registration before reading or cancelling") {
        actions.clear()
        requireNotNull(barrier.tryExclusive()).use {
            check(reconcile(listOf(plan)) { error("must not read") } == SafetyReminderState.SYSTEM_UNAVAILABLE)
            check(SafetyReminderReconciler.scheduleCurrent(plan, { error("must not read") }, ::schedule) == SafetyReminderState.SYSTEM_UNAVAILABLE)
        }
        check(actions.isEmpty())
    }
    test("cancellation propagates and releases admission") {
        check(runCatching { reconcile(listOf(plan)) { throw CancellationException() } }.exceptionOrNull() is CancellationException)
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("registration serialized and admission held through callback") {
        val pool = Executors.newFixedThreadPool(2)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val next = CountDownLatch(1)
        try {
            val first = pool.submit<SafetyReminderState> {
                SafetyReminderReconciler.reconcile(emptyList(), { snapshot(plan) }, {}, {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    SafetyReminderState.SCHEDULED_INEXACTLY
                })
            }
            check(entered.await(5, TimeUnit.SECONDS))
            check(barrier.tryExclusive() == null)
            val second = pool.submit<SafetyReminderState> {
                SafetyReminderReconciler.reconcile(emptyList(), { next.countDown(); snapshot(other) }, {}, { SafetyReminderState.SCHEDULED_INEXACTLY })
            }
            check(!next.await(100, TimeUnit.MILLISECONDS))
            release.countDown()
            check(first.get(5, TimeUnit.SECONDS) == SafetyReminderState.SCHEDULED_INEXACTLY)
            check(second.get(5, TimeUnit.SECONDS) == SafetyReminderState.SCHEDULED_INEXACTLY)
            requireNotNull(barrier.tryExclusive()).close()
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }
    test("delivery rejects obsolete, early and ambiguous reminders") {
        actions.clear()
        fun deliver(plans: SafetyLoadResult, now: Long, warning: Boolean = false) =
            SafetyReminderReconciler.deliverCurrent(plan, warning, { now }, { plans }) { actions.add("notify") }
        check(!deliver(snapshot(changed), 10_000L))
        check(!deliver(snapshot(plan.copy(status = SafetyPlanStatus.RETURNED)), 10_000L))
        check(!deliver(snapshot(), 10_000L))
        check(!deliver(snapshot(plan, changed), 10_000L))
        check(!deliver(SafetyLoadResult.Failure("bad"), 10_000L))
        check(!deliver(snapshot(plan), 9_999L))
        check(!deliver(snapshot(plan), 10_000L, warning = true))
        check(actions.isEmpty())
        check(deliver(snapshot(plan), 9_999L, warning = true))
        check(deliver(snapshot(plan), 10_000L))
        check(actions == listOf("notify", "notify"))
    }
    test("read-only notification delivery remains available during restore admission") {
        actions.clear()
        requireNotNull(barrier.tryExclusive()).use {
            check(SafetyReminderReconciler.deliverCurrent(plan, false, { 10_000L }, { snapshot(plan) }) {
                actions.add("notify")
            })
        }
        check(actions == listOf("notify"))
    }
    test("notification delivery and obsolete cancellation are serialized") {
        val pool = Executors.newFixedThreadPool(2)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val requested = CountDownLatch(1)
        val read = CountDownLatch(1)
        actions.clear()
        try {
            val delivery = pool.submit<Boolean> {
                SafetyReminderReconciler.deliverCurrent(plan, false, { 10_000L }, { snapshot(plan) }) {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    actions.add("notify")
                }
            }
            check(entered.await(5, TimeUnit.SECONDS))
            val reconciliation = pool.submit<SafetyReminderState> {
                requested.countDown()
                reconcile(listOf(plan)) { read.countDown(); snapshot(changed) }
            }
            check(requested.await(5, TimeUnit.SECONDS))
            check(!read.await(100, TimeUnit.MILLISECONDS))
            release.countDown()
            check(delivery.get(5, TimeUnit.SECONDS))
            check(reconciliation.get(5, TimeUnit.SECONDS) == SafetyReminderState.SCHEDULED_INEXACTLY)
            check(actions == listOf("notify", "cancel:a", "schedule:a:20000"))
            check(!SafetyReminderReconciler.deliverCurrent(plan, false, { 10_000L }, { snapshot(changed) }) {
                error("obsolete delivery")
            })
        } finally {
            release.countDown()
            pool.shutdownNow()
        }
    }
    println("Safety reminder reconciliation: $count scenarios passed")
}
