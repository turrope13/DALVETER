package ru.dikora.app.ui.screens

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEmpty
import ru.dikora.app.data.journal.OutingEntity

/** Keep records and load state in the same emission, including refresh and failure. */
internal sealed interface HomeJournalState {
    data object Loading : HomeJournalState
    data object Unavailable : HomeJournalState
    data class Ready(val records: List<OutingEntity>) : HomeJournalState
}

internal fun homeJournalStates(
    observe: () -> Flow<List<OutingEntity>>
): Flow<HomeJournalState> = flow<HomeJournalState> {
    observe().collect { emit(HomeJournalState.Ready(it.toList())) }
}.onEmpty {
    emit(HomeJournalState.Unavailable)
}.catch { failure ->
    if (failure is CancellationException || failure !is Exception) throw failure
    emit(HomeJournalState.Unavailable)
}
