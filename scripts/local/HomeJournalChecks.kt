package ru.dikora.app.ui.screens

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelAndJoin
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
    test("transient open failure retries once") {
        var attempts = 0
        val states = homeJournalStates {
            if (++attempts == 1) throw IOException("temporary")
            flowOf(listOf(trip))
        }.toList()
        check(attempts == 2 && states == listOf(HomeJournalState.Ready(listOf(trip))))
    }
    test("ready then failed read and empty retry clears stale records") {
        var attempts = 0
        val states = homeJournalStates {
            if (++attempts == 1) flow { emit(listOf(trip)); throw IOException("temporary") }
            else emptyFlow()
        }.toList()
        check(attempts == 2 && states == listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Unavailable))
    }
    test("ready then failure and successful retry refreshes records") {
        var attempts = 0
        val states = homeJournalStates {
            if (++attempts == 1) flow { emit(listOf(trip)); throw IOException("temporary") }
            else flowOf(emptyList())
        }.toList()
        check(attempts == 2 && states == listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Ready(emptyList())))
    }
    test("persistent IO failure stops after one retry") {
        var attempts = 0
        val states = homeJournalStates {
            val first = ++attempts == 1
            flow { if (first) emit(listOf(trip)); throw IOException("persistent") }
        }.toList()
        check(attempts == 2 && states == listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Unavailable))
    }
    test("cancelling failed subscription prevents retry") {
        var attempts = 0
        val failed = CompletableDeferred<Unit>()
        val states = mutableListOf<HomeJournalState>()
        val collector = launch {
            homeJournalStates {
                attempts++
                flow { emit(listOf(trip)); failed.complete(Unit); throw IOException("temporary") }
            }.collect { states.add(it) }
        }
        failed.await()
        collector.cancelAndJoin()
        check(attempts == 1 && states == listOf(HomeJournalState.Ready(listOf(trip))))
    }
    println("Home journal: $passed scenarios")
}
