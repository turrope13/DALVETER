package ru.dikora.app.ui.screens

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind

fun main() = runBlocking {
    var passed = 0
    val trip = OutingEntity(id = "test-trip", kind = OutingKind.FISHING, title = "Тест", startedAt = 1L)
    suspend fun test(name: String, body: suspend () -> Unit) { body(); passed++; println("PASS $name") }
    test("empty stream differs from empty diary") {
        check(homeJournalStates { emptyFlow() }.single() == HomeJournalState.Unavailable)
        check(homeJournalStates { flowOf(emptyList()) }.single() == HomeJournalState.Ready(emptyList()))
    }
    test("failed read discards prior records; retry recovers") {
        var attempts = 0
        val stream = homeJournalStates { flow { emit(listOf(trip)); if (++attempts == 1) error("read failed") } }
        check(stream.toList() == listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Unavailable))
        check(stream.single() == HomeJournalState.Ready(listOf(trip)))
    }
    test("opening failure is not empty diary") {
        check(homeJournalStates { error("open failed") }.single() == HomeJournalState.Unavailable)
    }
    test("cancellation after successful emission propagates") {
        val seen = mutableListOf<HomeJournalState>()
        try {
            homeJournalStates { flow { emit(listOf(trip)); throw CancellationException("closed") } }.collect { seen.add(it) }
            error("cancellation swallowed")
        } catch (_: CancellationException) { check(seen == listOf(HomeJournalState.Ready(listOf(trip)))) }
    }
    test("independent subscriptions do not share records") {
        check(homeJournalStates { flowOf(listOf(trip)) }.single() == HomeJournalState.Ready(listOf(trip)))
        check(homeJournalStates { flowOf(emptyList()) }.single() == HomeJournalState.Ready(emptyList()))
    }
    test("source mutation cannot change prior confirmed state") {
        val rows = mutableListOf(trip)
        val states = homeJournalStates { flow { emit(rows); rows.clear(); emit(rows) } }.toList()
        check(states == listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Ready(emptyList())))
    }
    println("Home journal: $passed scenarios")
}
