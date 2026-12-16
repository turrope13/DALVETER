package ru.dikora.app.data.core

fun main() {
    var cases = 0
    for (mask in 0 until 32) {
        val loaded = mask and 1 != 0
        val failed = mask and 2 != 0
        val incomplete = mask and 4 != 0
        val attention = mask and 8 != 0
        val urgent = mask and 16 != 0
        val expected = listOf(
            failed to IntegrityLevel.UNAVAILABLE,
            !loaded to IntegrityLevel.CHECKING,
            urgent to IntegrityLevel.URGENT,
            attention to IntegrityLevel.ATTENTION,
            incomplete to IntegrityLevel.PARTIAL,
            true to IntegrityLevel.CLEAR,
        ).first { it.first }.second
        check(integrityLevel(loaded, failed, incomplete, attention, urgent) == expected) { "mask=$mask" }
        cases++
    }
    check(integrityLevel(true, false, false, false) == IntegrityLevel.CLEAR)
    cases++
    val all = IntegrityLevel.entries
    for (first in all) {
        for (second in all) {
            val summary = IntegritySummary(listOf(first, second))
            check(summary.clearCount + summary.attentionCount + summary.unknownCount == 2)
            check(summary.clearCount == listOf(first, second).count { it == IntegrityLevel.CLEAR })
            check(summary.attentionCount == listOf(first, second).count { it in setOf(IntegrityLevel.ATTENTION, IntegrityLevel.URGENT) })
            cases++
        }
    }
    val empty = IntegritySummary(emptyList())
    check(empty.clearCount == 0 && empty.attentionCount == 0 && empty.unknownCount == 0)
    cases++
    println("PASS: $cases integrity classification and aggregation cases")
}
