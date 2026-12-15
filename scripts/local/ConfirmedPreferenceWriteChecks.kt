package ru.dikora.app.data

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

private val barrier = LocalRestoreWriteBarrier.instance
private fun checkResult(expected: PreferenceWriteResult, actual: PreferenceWriteResult) {
    check(expected == actual) { "Expected $expected, got $actual" }
}

fun main() {
    var value = false
    var calls = 0
    fun save(next: Boolean) = ConfirmedPreferenceWrite.save(next, {
        calls++
        value = it
        true
    }, { value })
    checkResult(PreferenceWriteResult.CONFIRMED, save(true))
    check(value && calls == 1)
    requireNotNull(barrier.tryExclusive()).use {
        checkResult(PreferenceWriteResult.BLOCKED, save(false))
        check(value && calls == 1)
    }
    checkResult(PreferenceWriteResult.UNCERTAIN,
        ConfirmedPreferenceWrite.save(false, { value = it; false }, { value }))
    check(!value)
    checkResult(PreferenceWriteResult.UNCERTAIN,
        ConfirmedPreferenceWrite.save(true, { true }, { false }))
    checkResult(PreferenceWriteResult.UNCERTAIN,
        ConfirmedPreferenceWrite.save(true, { throw IllegalStateException() }, { false }))
    checkResult(PreferenceWriteResult.UNCERTAIN,
        ConfirmedPreferenceWrite.save(true, { true }, { throw ClassCastException() }))
    requireNotNull(barrier.tryExclusive()).close()
    val pool = Executors.newFixedThreadPool(2)
    val entered = CountDownLatch(1)
    val release = CountDownLatch(1)
    try {
        val first = pool.submit<PreferenceWriteResult> {
            ConfirmedPreferenceWrite.save(true, { value = it; true }, {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                value
            })
        }
        check(entered.await(5, TimeUnit.SECONDS))
        check(barrier.tryExclusive() == null)
        val second = pool.submit<PreferenceWriteResult> { save(false) }
        release.countDown()
        checkResult(PreferenceWriteResult.CONFIRMED, first.get(5, TimeUnit.SECONDS))
        checkResult(PreferenceWriteResult.CONFIRMED, second.get(5, TimeUnit.SECONDS))
        check(!value)
        requireNotNull(barrier.tryExclusive()).close()
    } finally {
        release.countDown()
        pool.shutdownNow()
    }
    println("PASS: confirmed, blocked, false commit, readback mismatch, commit exception, read exception, concurrent serialized writers and exclusive denial during readback")
}
