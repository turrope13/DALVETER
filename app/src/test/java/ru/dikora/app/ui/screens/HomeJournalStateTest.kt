package ru.dikora.app.ui.screens

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind

class HomeJournalStateTest {
    private val trip = OutingEntity(id = "trip", kind = OutingKind.FISHING, title = "Озеро", startedAt = 1L)

    @Test fun noEmissionIsNotAnEmptyDiary() = runBlocking {
        assertSame(HomeJournalState.Unavailable, homeJournalStates { emptyFlow() }.single())
        assertEquals(HomeJournalState.Ready(emptyList()), homeJournalStates { flowOf(emptyList()) }.single())
    }

    @Test fun readFailureRemovesOldRecordsAndResubscriptionRecovers() = runBlocking {
        var attempts = 0
        val states = homeJournalStates {
            flow {
                emit(listOf(trip))
                if (++attempts == 1) error("simulated storage failure")
            }
        }
        val ready = HomeJournalState.Ready(listOf(trip))
        assertEquals(listOf(ready, HomeJournalState.Unavailable), states.toList())
        assertEquals(ready, states.single())
    }

    @Test fun failureBeforeOpeningFlowIsUnavailable() = runBlocking {
        assertSame(HomeJournalState.Unavailable, homeJournalStates { error("cannot open") }.single())
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsPropagated() {
        runBlocking { homeJournalStates { throw CancellationException("left screen") }.collect() }
    }
    @Test fun confirmedSnapshotIsIndependentOfMutableSource() = runBlocking {
        val rows = mutableListOf(trip)
        val states = homeJournalStates { flow { emit(rows); rows.clear(); emit(rows) } }.toList()
        assertEquals(listOf(HomeJournalState.Ready(listOf(trip)), HomeJournalState.Ready(emptyList())), states)
    }
}
