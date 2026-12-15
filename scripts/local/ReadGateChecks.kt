package dalveter.ai.engine

import java.util.concurrent.Callable
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

fun main(args: Array<String>) {
    val pool = Executors.newFixedThreadPool(8)
    var passed = 0
    fun checkCase(name: String, run: () -> Unit) { run(); passed++; println("PASS $name") }
    fun CountDownLatch.awaitChecked() { check(await(5, TimeUnit.SECONDS)) { "fixture timeout" } }
    val data = ReadResult("synthetic fixture", "test", null)
    fun pausedGate(): Triple<ReadGate, CountDownLatch, CountDownLatch> {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        return Triple(ReadGate(ReadAdapter { entered.countDown(); release.awaitChecked(); data }), entered, release)
    }
    try {
        if (args.firstOrNull() == "baseline") {
            val (gate, entered, release) = pausedGate()
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            val task = pool.submit(Callable { gate.execute(token) })
            try { entered.awaitChecked(); gate.revoke() } finally { release.countDown() }
            check(task.get(5, TimeUnit.SECONDS) == data)
            println("BASELINE_REVOKED_RESULT_DELIVERED")
            return
        }
        checkCase("no consent and foreign token") {
            val gate = ReadGate(ReadAdapter { error("must not run") })
            check(gate.approve(ReadAction.ReviewRoute, false) == null)
            val foreign = ReadGate(ReadAdapter { data }).approve(ReadAction.CheckEquipment, true)!!
            check(gate.execute(foreign) == null)
        }
        checkCase("one use") {
            val gate = ReadGate(ReadAdapter { data })
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            check(gate.execute(token) == data && gate.execute(token) == null)
        }
        checkCase("pending revoke") {
            val gate = ReadGate(ReadAdapter { error("must not run") })
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            gate.revoke(); check(gate.execute(token) == null)
        }
        checkCase("in-flight revoke suppresses result") {
            val (gate, entered, release) = pausedGate()
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            val task = pool.submit(Callable { gate.execute(token) })
            try { entered.awaitChecked(); gate.revoke() } finally { release.countDown() }
            check(task.get(5, TimeUnit.SECONDS) == null)
        }
        checkCase("replacement suppresses result and busy attempt keeps new approval") {
            val (gate, entered, release) = pausedGate()
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            val task = pool.submit(Callable { gate.execute(token) })
            val next = try {
                entered.awaitChecked()
                gate.approve(ReadAction.CheckEquipment, true)!!.also { check(gate.execute(it) == null) }
            } finally { release.countDown() }
            check(task.get(5, TimeUnit.SECONDS) == null)
            check(gate.execute(next) == data && gate.execute(next) == null)
        }
        checkCase("explicit denial revokes in-flight delivery") {
            val (gate, entered, release) = pausedGate()
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            val task = pool.submit(Callable { gate.execute(token) })
            try { entered.awaitChecked(); check(gate.approve(ReadAction.ReviewRoute, false) == null) }
            finally { release.countDown() }
            check(task.get(5, TimeUnit.SECONDS) == null)
        }
        checkCase("cancellation propagates and releases busy state") {
            val calls = AtomicInteger()
            val gate = ReadGate(ReadAdapter { if (calls.getAndIncrement() == 0) throw CancellationException(); data })
            val token = gate.approve(ReadAction.ReviewRoute, true)!!
            check(runCatching { gate.execute(token) }.exceptionOrNull() is CancellationException)
            check(gate.execute(token) == null)
            check(gate.execute(gate.approve(ReadAction.CheckEquipment, true)!!) == data)
        }
        checkCase("ordinary failure releases busy state") {
            val calls = AtomicInteger()
            val gate = ReadGate(ReadAdapter { if (calls.getAndIncrement() == 0) error("fixture"); data })
            check(gate.execute(gate.approve(ReadAction.ReviewRoute, true)!!) == null)
            check(gate.execute(gate.approve(ReadAction.ReviewRoute, true)!!) == data)
        }
        checkCase("100 races, eight contenders, exactly one read per approval") {
            repeat(100) {
                val calls = AtomicInteger()
                val gate = ReadGate(ReadAdapter { calls.incrementAndGet(); data })
                val token = gate.approve(ReadAction.ReviewRoute, true)!!
                val start = CountDownLatch(1)
                val tasks = List(8) { pool.submit(Callable { start.awaitChecked(); gate.execute(token) }) }
                start.countDown()
                check(tasks.count { it.get(5, TimeUnit.SECONDS) == data } == 1)
                check(calls.get() == 1)
            }
        }
        println("READ_GATE_PASS=$passed; CONCURRENT_RACES=100")
    } finally { pool.shutdownNow() }
}
