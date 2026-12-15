package ru.dikora.app.data.armory

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    test("initial screen closed") { val s=ArmoryVisibility();check(!s.foreground && s.ticket()==null && !s.accepts(0)) }
    test("foreground permits current ticket") { val s=ArmoryVisibility();s.start();val t=s.ticket();check(t!=null && s.accepts(t)) }
    test("background invalidates result") { val s=ArmoryVisibility();s.start();val t=s.ticket();s.stop();check(!s.accepts(t) && s.ticket()==null) }
    test("resume cannot accept old result") { val s=ArmoryVisibility();s.start();val t=s.ticket();s.stop();s.start();check(!s.accepts(t) && s.accepts(s.ticket())) }
    test("duplicate lifecycle events do not invalidate active ticket") { val s=ArmoryVisibility();s.stop();s.start();val t=s.ticket();s.start();check(s.accepts(t));s.stop();s.stop();s.start();check(!s.accepts(t)) }
    test("repeated transitions") { val s=ArmoryVisibility();repeat(10000){s.start();val t=s.ticket();check(s.accepts(t));s.stop();check(!s.accepts(t));s.start();check(!s.accepts(t));s.stop()} }
    println("Armory privacy: $count scenarios passed")
}
