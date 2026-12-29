package ru.dikora.app.data.journal

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.PlaceVisitMutationResult
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import ru.dikora.app.ui.screens.*
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class OrdinaryDiaryRoomGuardTest {
    @Test fun restoreDenialStaleRowAndPendingPlaceLeaveRoomUnchangedAcrossRepositoryRecreation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "ordinary-diary-test-${UUID.randomUUID()}.db"
        val database = JournalDatabase.create(context, dbName)
        val visits = PlaceVisitStore(context)
        try {
            fun repo() = JournalRepository(database, NoDiaryPhotoAccess, visits) { 200L }
            val draft = OrdinaryDiaryDraft(UUID.randomUUID(), "Синтетическая прогулка", "Заметка", 100L)
            val store = RoomOrdinaryDiaryStore(repo())
            val lease = requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive())
            lease.use {
                assertTrue(runCatching { runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)) }.isFailure)
                assertTrue(store.load().isEmpty())
            }
            assertEquals(draft.id.toString(), runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
            val created = store.load().single()
            // Recreated adapter uses real Room, not a retained in-memory row or replayed draft.
            val recreated = RoomOrdinaryDiaryStore(repo())
            assertNull(runOrdinaryDiaryOperation(recreated, DiaryOperation.Create(draft)).confirmedId)
            assertTrue(runCatching { repo().finishOrdinaryDiaryOuting(created.copy(updatedAt = created.updatedAt - 1)) }.isFailure)
            assertEquals(listOf(created), recreated.load())
            assertEquals(PlaceVisitMutationResult.Updated,
                visits.prepareChange(created.id, null, created.updatedAt, "synthetic-place"))
            val linksBefore = visits.load()
            assertTrue(runCatching { repo().finishOrdinaryDiaryOuting(created) }.isFailure)
            assertEquals(linksBefore, visits.load())
            assertEquals(listOf(created), recreated.load())
        } finally {
            database.close()
            context.deleteDatabase(dbName)
        }
        Unit
    }
}
