package ru.dikora.app.data.core

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/** Test-only in-memory Android boundary. Production store and restore barrier are compiled unchanged. */
private class MemoryPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()
    var failWrite = false
    override val all: Map<String, *> get() = synchronized(values) { values.toMap() }
    fun force(key: String, value: Any?) { synchronized(values) { values[key] = value } }
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val staged = mutableMapOf<String, String?>()
        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { staged[key] = value }
        override fun commit(): Boolean = synchronized(values) {
            if (failWrite) false else { values.putAll(staged); true }
        }
    }
}
private class MemoryContext(val prefs: MemoryPreferences = MemoryPreferences()) : Context() {
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = prefs
}
private var passed = 0
private fun test(name: String, block: () -> Unit) { block(); passed++; println("PASS $name") }
fun main() {
    val ctx = MemoryContext(); val a = WorkspaceShortcutStore(ctx); val b = WorkspaceShortcutStore(ctx)
    val map = listOf(WorkspaceShortcut.MAP); val gear = listOf(WorkspaceShortcut.GEAR)
    test("actual store defaults") { check(a.loadSettings() == defaultWorkspaceShortcuts to WorkspaceDensity.STANDARD) }
    test("actual store preserves keys and format") {
        check(a.save(map, WorkspaceDensity.COMFORT)); check(ctx.prefs.all == mapOf("shortcuts" to "MAP", "density" to "COMFORT"))
    }
    test("actual store stale editor rejected across instances") {
        val expected = a.loadSnapshot(); check(b.save(gear, WorkspaceDensity.COMPACT)); check(!a.saveIfUnchanged(expected, map, WorkspaceDensity.STANDARD)); check(b.loadSettings() == gear to WorkspaceDensity.COMPACT)
    }
    test("actual store density only edit invalidates baseline") {
        val expected = a.loadSnapshot(); check(b.save(gear, WorkspaceDensity.STANDARD)); check(!a.saveIfUnchanged(expected,map,WorkspaceDensity.STANDARD))
    }
    test("actual store default density comes from current snapshot") { check(a.save(map)); check(a.loadDensity()==WorkspaceDensity.STANDARD) }
    test("actual store duplicate list rejected") { val old=a.loadSnapshot(); check(!a.save(listOf(WorkspaceShortcut.MAP,WorkspaceShortcut.MAP))); check(a.loadSnapshot()==old) }
    test("actual store write failure reported") { val old=a.loadSnapshot(); ctx.prefs.failWrite=true; try { check(!a.save(gear));check(a.loadSnapshot()==old) } finally {ctx.prefs.failWrite=false} }
    test("actual store exclusive restore blocks writes") { val old=a.loadSnapshot(); requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {check(!a.save(gear));check(a.loadSnapshot()==old)} }
    test("actual store malformed preference not overwritten") { ctx.prefs.force("density",123); check(runCatching{a.save(map)}.isFailure); check(ctx.prefs.all["density"]==123);ctx.prefs.force("density","STANDARD") }
    test("actual store equivalent decoded raw change rejected") { val expected=a.loadSnapshot();ctx.prefs.force("shortcuts","MAP,UNKNOWN");check(!a.saveIfUnchanged(expected,gear,WorkspaceDensity.STANDARD));check(ctx.prefs.all["shortcuts"]=="MAP,UNKNOWN") }
    test("actual store two simultaneous editors only one commits") {
        val expected=a.loadSnapshot(); val start=CountDownLatch(1);val done=CountDownLatch(2);val successes=AtomicInteger();val errors=AtomicInteger()
        listOf(a to map,b to gear).forEach { (store,choice) -> Thread {try{start.await();if(store.saveIfUnchanged(expected,choice,WorkspaceDensity.COMFORT))successes.incrementAndGet()}catch(_:Throwable){errors.incrementAndGet()}finally{done.countDown()}}.start() }
        start.countDown();check(done.await(5,java.util.concurrent.TimeUnit.SECONDS));check(errors.get()==0&&successes.get()==1)
    }
    test("actual store unrelated preferences preserved") {ctx.prefs.force("other","keep");check(a.save(gear));check(ctx.prefs.all["other"]=="keep")}
    println("CYCLE036 STORE PASS $passed")
}
