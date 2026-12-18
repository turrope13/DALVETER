package ru.dikora.app.ui.screens

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.retryWhen
import ru.dikora.app.data.journal.OutingEntity

private const val HOME_JOURNAL_RETRY_DELAY_MS = 500L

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
    // Applied to each individual subscription, including an empty retry.
    emit(HomeJournalState.Unavailable)
}.retryWhen { failure, attempt ->
    if (failure is IOException && attempt == 0L) {
        delay(HOME_JOURNAL_RETRY_DELAY_MS)
        true
    } else false
}.catch { failure ->
    if (failure is CancellationException || failure !is Exception) throw failure
    emit(HomeJournalState.Unavailable)
}
