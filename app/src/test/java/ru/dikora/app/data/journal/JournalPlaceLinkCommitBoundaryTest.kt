package ru.dikora.app.data.journal

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalPlaceLinkCommitBoundaryTest {
    @Test
    fun cancelledReturnAfterRoomCommitKeepsNewPlaceLink() = runBlocking {
        withFixture { context, name, store, initial, original ->
            initial.close()
            val roomTasks = LinkedBlockingQueue<Runnable>()
            val returnTasks = LinkedBlockingQueue<Runnable>()
            val dispatcher = object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) {
                    returnTasks.add(block)
                }
            }
            val worker = Executors.newSingleThreadExecutor()
            val active = Room.databaseBuilder(context, JournalDatabase::class.java, name)
                .setTransactionExecutor(Executor { roomTasks.add(it) })
                .build()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            var heldReturn: Runnable? = null
            try {
                val caller = scope.async(start = CoroutineStart.UNDISPATCHED) {
                    update(JournalRepository(active, unusedPhotos, store), original)
                }
                // The transaction cannot finish before the caller has suspended.
                worker.submit(takeTask(roomTasks)).get(10, TimeUnit.SECONDS)
                val deliver = takeTask(returnTasks)
                heldReturn = deliver
                // A separate Room connection can already see the exact new committed revision.
                val committed = JournalDatabase.create(context, name).closeAfter {
                    requireNotNull(it.journalDao().getOuting(original.id))
                }
                assertEquals("changed outing", committed.title)
                assertTrue(committed.updatedAt > original.updatedAt)
                assertTrue(links(store).any {
                    it.outingId == committed.id && it.pendingUpdatedAt == committed.updatedAt && it.placeId == "new-place"
                })
                caller.cancel()
                heldReturn = null
                deliver.run()
                assertTrue("Caller received cancellation", caller.isCancelled && caller.isCompleted)

                JournalDatabase.create(context, name).closeAfter {
                    assertEquals(committed, it.journalDao().getOuting(original.id))
                }
                val reopenedStore = PlaceVisitStore(context)
                assertEquals("new-place", reopenedStore.effectivePlaceId(links(reopenedStore), committed.id, committed.updatedAt))
            } finally {
                scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
                heldReturn?.run()
                active.close()
                worker.shutdownNow()
            }
        }
    }

    @Test
    fun ordinarySqlAbortRetainsOldRevisionAndRemovesUncommittedPlaceLink() = runBlocking {
        withFixture { _, _, store, database, original ->
            withContext(Dispatchers.IO) {
                database.openHelper.writableDatabase.execSQL(
                    """
                    CREATE TRIGGER reject_synthetic_outing_update
                    BEFORE UPDATE ON journal_outings
                    BEGIN SELECT RAISE(ABORT, 'synthetic update refusal'); END
                    """.trimIndent()
                )
            }
            val failure = runCatching { update(JournalRepository(database, unusedPhotos, store), original) }.exceptionOrNull()
            assertTrue("Expected SQLite trigger rejection, got $failure", failure is SQLiteConstraintException)
            assertEquals(original, database.journalDao().getOuting(original.id))
            val remaining = links(store).filter { it.outingId == original.id }
            assertEquals(1, remaining.size)
            assertEquals(null, remaining.single().pendingUpdatedAt)
            assertEquals("old-place", store.effectivePlaceId(remaining, original.id, original.updatedAt))
        }
    }

    private suspend fun update(repository: JournalRepository, original: OutingEntity) {
        repository.updateOuting(
            original.id, original.kind, "changed outing", original.startedAt, original.place,
            original.note, original.finalComment, PlaceLinkChange.Set("new-place")
        )
    }

    private suspend fun withFixture(block: suspend (Context, String, PlaceVisitStore, JournalDatabase, OutingEntity) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "journal-boundary-${UUID.randomUUID()}.db"
        val store = PlaceVisitStore(context)
        JournalDatabase.create(context, name).closeAfter { database ->
            val original = JournalRepository(database, unusedPhotos, store)
                .startOuting(OutingKind.FISHING, "original outing", 100, null, null, "old-place")
            try {
                block(context, name, store, database, original)
            } finally {
                store.removeOuting(original.id)
            }
        }
        context.deleteDatabase(name)
    }

    private inline fun <T> JournalDatabase.closeAfter(block: (JournalDatabase) -> T): T =
        try { block(this) } finally { close() }

    private fun links(store: PlaceVisitStore) = (store.load() as PlaceVisitLoadResult.Success).links

    private fun takeTask(queue: LinkedBlockingQueue<Runnable>): Runnable =
        requireNotNull(queue.poll(10, TimeUnit.SECONDS)) { "Timed out waiting for controlled continuation" }

    private val unusedPhotos = object : JournalPhotoStore {
        override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto = error("No media in this fixture")
        override fun delete(localFileName: String) = error("No media in this fixture")
        override fun file(localFileName: String): File = error("No media in this fixture")
    }
}
