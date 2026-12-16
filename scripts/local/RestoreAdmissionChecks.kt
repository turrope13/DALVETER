package ru.dikora.app.data.backup

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.CancellationException

fun main() {
    var passed=0
    fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
    val barrier=LocalRestoreWriteBarrier.instance
    test("admitted writer blocks exclusive across threads until cleanup") {
        val pool=Executors.newSingleThreadExecutor()
        val entered=CountDownLatch(1)
        val release=CountDownLatch(1)
        try {
            val writer=pool.submit<Unit> {
                withRestoreDocumentWrite({ error("Unexpected denial") }) {
                    entered.countDown()
                    check(release.await(5,TimeUnit.SECONDS))
                }
            }
            check(entered.await(5,TimeUnit.SECONDS))
            check(barrier.state().writers==1 && barrier.tryExclusive()==null)
            release.countDown()
            writer.get(5,TimeUnit.SECONDS)
            requireNotNull(barrier.tryExclusive()).close()
        } finally { release.countDown(); pool.shutdownNow() }
    }
    test("exclusive denies synchronous blocks without invoking mutation") {
        var mutations=0
        requireNotNull(barrier.tryExclusive()).use {
            check(!withRestoreDocumentWrite({ false }) { mutations++; true })
            check(mutations==0 && barrier.state().writers==0)
        }
        check(withRestoreDocumentWrite({ false }) { mutations++; true } && mutations==1)
    }
    test("nested writer cancellation releases both leases") {
        val cancelled=CancellationException("test")
        val failure=runCatching {
            withRestoreDocumentWrite({ error("Unexpected denial") }) {
                withRestoreDocumentWrite({ error("Unexpected denial") }) {
                    check(barrier.state().writers==2 && barrier.tryExclusive()==null)
                    throw cancelled
                }
            }
        }
        check(failure.exceptionOrNull()===cancelled && barrier.state().writers==0)
        requireNotNull(barrier.tryExclusive()).close()
    }
    test("closed exclusive lease never regains authority") {
        val old=requireNotNull(barrier.tryExclusive())
        old.close()
        requireNotNull(barrier.tryExclusive()).use { current ->
            check(!old.isHeld() && current.isHeld())
            old.close()
            check(current.isHeld() && barrier.tryWriter()==null)
        }
        check(!barrier.state().exclusive)
    }
    println("Restore admission: "+passed+" scenarios passed")
}
