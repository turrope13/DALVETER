package ru.dikora.app.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.map.*
import java.util.concurrent.*

internal fun fixturePrefs(): SharedPreferences =
    ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("c003-" + java.util.UUID.randomUUID(), Context.MODE_PRIVATE)

internal val fixtureRoute = SavedRoute("c003", "Synthetic C003",
    listOf(RouteStop("a", "A", null), RouteStop("b", "B", null)), false)

// Only intercept the Android persistence boundary. Keep the production
// restore lock, parser, encoder, route CAS, commit decision and readback.
internal class CommitProbe(private val backing: SharedPreferences,
    private val action: (SharedPreferences.Editor) -> Boolean) : SharedPreferences by backing {
    override fun edit(): SharedPreferences.Editor {
        val real = backing.edit()
        return object : SharedPreferences.Editor by real {
            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                real.putString(key, value)
                return this
            }
            override fun commit() = action(real)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class C003RouteStoreTest {
    @Test fun rejectedCleanupDoesNotLeakPermitAndLegacyMergeHasNoEditorReceipt() {
        val rejected = RouteOperation()
        var performed = 0
        rejected.onCancel { performed++ }
        assertTrue(rejected.cancel(Executor { throw RejectedExecutionException("synthetic rejection") }))
        assertEquals(0, performed)
        val next = RouteOperation()
        next.onCancel { performed++ }
        assertTrue(next.cancel(Executor { it.run() }))
        assertEquals(1, performed)
        assertFalse(next.cancel(Executor { it.run() }))
        val source = RouteStore(fixturePrefs())
        source.saveIfUnchanged(fixtureRoute, null).getOrThrow()
        val snapshot = source.exportRouteTransferSnapshot().getOrThrow()
        val previous = editorWriteStatus.value
        RouteStore(fixturePrefs()).mergeImport(snapshot, emptySet()).getOrThrow()
        assertEquals(previous, editorWriteStatus.value)
    }

    @Test fun cancelAfterValidationBeforeClaim() {
        val raw = fixturePrefs()
        var commits = 0
        val store = RouteStore(CommitProbe(raw) { commits++; it.commit() })
        val op = RouteOperation()
        val ready = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        try {
            val result = pool.submit<Throwable?> {
                store.saveIfUnchanged(fixtureRoute, null) {
                    op.checkReading()
                    ready.countDown()
                    check(resume.await(10, TimeUnit.SECONDS))
                    op.claimWrite()
                }.exceptionOrNull()
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            assertTrue(op.cancel(Executor { it.run() }))
            resume.countDown()
            assertTrue(result.get(10, TimeUnit.SECONDS) is CancellationException)
            assertEquals(0, commits)
            assertTrue(raw.all.isEmpty())
        } finally {
            resume.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun claimWinsAndReopenSeesExactlyOneRoute() {
        val raw = fixturePrefs()
        val op = RouteOperation()
        var commits = 0
        val store = RouteStore(CommitProbe(raw) {
            commits++
            assertEquals(EditorWrite.WRITING, editorWriteStatus.value?.state)
            assertFalse(op.cancel(Executor { it.run() }))
            it.commit()
        })
        store.saveIfUnchanged(fixtureRoute, null, op::claimWrite).getOrThrow()
        assertEquals(EditorWrite.CONFIRMED, editorWriteStatus.value?.state)
        assertTrue(store.saveIfUnchanged(fixtureRoute, null, op::claimWrite).isFailure)
        assertEquals(1, commits)
        assertEquals(listOf(fixtureRoute), RouteStore(raw).load().getOrThrow())
    }

    @Test fun casEditPreservesLibraryOrderAndCreationAppends() {
        val raw = fixturePrefs()
        val store = RouteStore(raw)
        val before = fixtureRoute.copy(id = "before")
        val target = fixtureRoute.copy(id = "target")
        val after = fixtureRoute.copy(id = "after")
        for (route in listOf(before, target, after)) store.saveIfUnchanged(route, null).getOrThrow()
        store.linkPlan("fixture-plan", target.id).getOrThrow()
        val edit = target.copy(title = "Edited target", stops = target.stops + RouteStop("extra", "Extra", null))
        store.saveIfUnchanged(edit, target, RouteOperation()::claimWrite).getOrThrow()
        assertEquals(listOf(before, edit, after), RouteStore(raw).load().getOrThrow())
        val created = fixtureRoute.copy(id = "created")
        store.saveIfUnchanged(created, null, RouteOperation()::claimWrite).getOrThrow()
        assertEquals(listOf(before, edit, after, created), RouteStore(raw).load().getOrThrow())
        assertEquals(target.id, store.linkedRouteId("fixture-plan").getOrThrow())
    }

    @Test fun staleBaselineNeverReachesClaim() {
        val raw = fixturePrefs()
        val first = RouteStore(raw)
        val other = RouteStore(raw)
        first.saveIfUnchanged(fixtureRoute, null).getOrThrow()
        val winner = fixtureRoute.copy(title = "winner")
        other.saveIfUnchanged(winner, fixtureRoute).getOrThrow()
        var reached = false
        val result = first.saveIfUnchanged(fixtureRoute.copy(title = "stale"), fixtureRoute) { reached = true }
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertFalse(reached)
        assertEquals(listOf(winner), other.load().getOrThrow())
    }

    @Test fun commitFalseEvenWithChangedMemoryAndFailedReadback() {
        for (mode in listOf("false", "falseWithVisibleValue", "trueWithoutWrite")) {
            val raw = fixturePrefs()
            val store = RouteStore(CommitProbe(raw) {
                if (mode == "falseWithVisibleValue") it.apply()
                mode == "trueWithoutWrite"
            })
            val op = RouteOperation()
            val result = store.saveIfUnchanged(fixtureRoute, null, op::claimWrite)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertEquals(EditorWrite.UNCONFIRMED, editorWriteStatus.value?.state)
            assertFalse(op.cancel(Executor { it.run() }))
            assertEquals(mode == "falseWithVisibleValue", RouteStore(raw).load().getOrThrow().isNotEmpty())
        }
    }

    @Test fun jsonClaimCancellationAndReadback() {
        val source = RouteStore(fixturePrefs())
        source.saveIfUnchanged(fixtureRoute, null).getOrThrow()
        val snapshot = source.exportRouteTransferSnapshot().getOrThrow()
        for (mode in listOf("cancel", "false", "stale", "success")) {
            val raw = fixturePrefs()
            val before = editorWriteStatus.value
            var commits = 0
            val op = RouteOperation()
            val store = RouteStore(CommitProbe(raw) {
                commits++
                assertFalse(op.cancel(Executor { it.run() }))
                when (mode) {
                    "false" -> false
                    "stale" -> true
                    else -> it.commit()
                }
            })
            val result = store.mergeImport(snapshot, emptySet()) {
                if (mode == "cancel") assertTrue(op.cancel(Executor { it.run() }))
                op.claimWrite()
            }
            assertEquals(if (mode == "cancel") 0 else 1, commits)
            if (mode == "cancel") {
                assertTrue(result.exceptionOrNull() is CancellationException)
                assertEquals(before, editorWriteStatus.value)
            } else {
                val receipt = requireNotNull(editorWriteStatus.value)
                assertTrue(receipt.json)
                assertEquals((before?.number ?: 0L) + 1, receipt.number)
                assertEquals(if (mode == "success") EditorWrite.CONFIRMED else EditorWrite.UNCONFIRMED, receipt.state)
            }
            assertEquals(mode == "success", result.isSuccess)
            assertEquals(if (mode == "success") listOf(fixtureRoute) else emptyList<SavedRoute>(),
                RouteStore(raw).load().getOrThrow())
        }
    }
}
