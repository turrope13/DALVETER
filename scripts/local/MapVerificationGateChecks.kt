import ru.dikora.app.data.map.MapVerificationGate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    val gate=MapVerificationGate()
    test("blank key rejected") { check(!gate.acquire("")) }
    test("same map verification excluded") { check(gate.acquire("a"));check(!gate.acquire("a"));check(gate.isActive("a")) }
    test("different map independent") { check(gate.acquire("b"));check(gate.isActive("a")&&gate.isActive("b")) }
    test("release permits retry") {gate.release("a");check(!gate.isActive("a"));check(gate.acquire("a"))}
    test("unknown release harmless") {gate.release("missing");check(gate.isActive("b"))}
    test("concurrent duplicate requests one winner") {val g=MapVerificationGate();val latch=CountDownLatch(1);val wins=AtomicInteger();val threads=List(24){thread {latch.await();if(g.acquire("shared"))wins.incrementAndGet()}};latch.countDown();threads.forEach {it.join()};check(wins.get()==1);g.release("shared");check(g.acquire("shared"))}
    println("Map verification gate: $passed scenarios")
}
