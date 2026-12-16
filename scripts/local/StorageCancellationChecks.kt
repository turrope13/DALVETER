package ru.dikora.app.data

import java.util.concurrent.CancellationException
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.data.core.FavoriteIdStore

fun main() {
    var passed = 0
    fun test(name: String, verify: () -> Unit) {
        verify()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
        println("PASS $name")
        passed++
    }
    val cancelled = CancellationException("cancelled")
    val fatal = AssertionError("fatal fixture")

    test("cancelled favorite read propagates, never writes") {
        var writes = 0
        val store = FavoriteIdStore(Any(), { throw cancelled }, { writes++; true })
        check(runCatching { store.load() }.exceptionOrNull() === cancelled)
        check(runCatching { store.setFavorite("new", true) }.exceptionOrNull() === cancelled)
        check(writes == 0)
    }
    test("cancelled favorite commit does not perform readback or retry") {
        var reads = 0
        var writes = 0
        val store = FavoriteIdStore(Any(), { reads++; listOf("old") }, { writes++; throw cancelled })
        check(runCatching { store.setFavorite("new", true) }.exceptionOrNull() === cancelled)
        check(reads == 1 && writes == 1)
    }
    test("cancelled favorite readback propagates after exactly one write") {
        var reads = 0
        var writes = 0
        val store = FavoriteIdStore(Any(), { if (++reads == 1) listOf("old") else throw cancelled },
            { writes++; true })
        check(runCatching { store.setFavorite("new", true) }.exceptionOrNull() === cancelled)
        check(reads == 2 && writes == 1)
    }
    test("bad favorite storage remains a recoverable failure without writes") {
        var writes = 0
        val store = FavoriteIdStore(Any(), { throw IllegalStateException("unreadable") }, { writes++; true })
        check(store.load().isFailure && store.setFavorite("new", true).isFailure && writes == 0)
    }
    test("fatal favorite write is not misreported as an uncertain write") {
        val store = FavoriteIdStore(Any(), { listOf("old") }, { throw fatal })
        check(runCatching { store.setFavorite("new", true) }.exceptionOrNull() === fatal)
    }
    test("preference commit cancellation propagates before readback") {
        var reads = 0
        check(runCatching { ConfirmedPreferenceWrite.save(true, { throw cancelled }, { reads++; true }) }
            .exceptionOrNull() === cancelled)
        check(reads == 0)
    }
    test("preference readback cancellation propagates without retry") {
        var writes = 0
        check(runCatching { ConfirmedPreferenceWrite.save(true, { writes++; true }, { throw cancelled }) }
            .exceptionOrNull() === cancelled)
        check(writes == 1)
    }
    println("Storage cancellation: $passed scenarios passed")
}
