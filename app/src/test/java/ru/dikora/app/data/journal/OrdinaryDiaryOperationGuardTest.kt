package ru.dikora.app.data.journal

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.ui.screens.*
import java.util.UUID

class OrdinaryDiaryOperationGuardTest {
    private val draft = OrdinaryDiaryDraft(UUID.fromString("00000000-0000-0000-0000-000000000111"), "Прогулка", "Личная запись", 100L)
    private fun active(kind: OutingKind = OutingKind.REST) = OutingEntity(id = draft.id.toString(), kind = kind,
        title = draft.title, note = draft.note, startedAt = draft.startedAt, updatedAt = 100L)
    private class Fake(var rows: List<OutingEntity> = emptyList()) : OrdinaryDiaryStore {
        var creates = 0
        var finishes = 0
        var deny = false
        var ambiguousCommit = false
        var staleRead = false
        override suspend fun load(): List<OutingEntity> = if (staleRead && creates > 0) emptyList() else rows
        override suspend fun create(draft: OrdinaryDiaryDraft): OutingEntity {
            creates++
            check(!deny)
            val row = OutingEntity(id = draft.id.toString(), kind = OutingKind.REST, title = draft.title,
                note = draft.note, startedAt = draft.startedAt, updatedAt = draft.startedAt)
            rows = rows + row
            check(!ambiguousCommit)
            return row
        }
        override suspend fun finish(expected: OutingEntity): OutingEntity {
            finishes++
            check(!deny)
            val row = expected.copy(status = OutingStatus.COMPLETED, completedAt = 101L, updatedAt = 101L, openSlot = null)
            rows = rows.map { if (it.id == row.id) row else it }
            check(!ambiguousCommit)
            return row
        }
    }
    @Test fun createReadbackAndReopenNeverReplaySameIdOrNewOpen() = runBlocking {
        val store = Fake()
        assertEquals(draft.id.toString(), runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft.copy(id = UUID.randomUUID()))).confirmedId)
        assertEquals(1, store.creates)
        val row = store.load().single()
        assertEquals(draft.id.toString(), runOrdinaryDiaryOperation(store, DiaryOperation.Finish(row)).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Finish(row)).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertEquals(1, store.finishes)
        assertEquals(1, store.creates)
    }
    @Test fun otherKindOpenAndAmbiguousRowsDenyBeforeMutation() = runBlocking {
        val old = active(OutingKind.FISHING)
        val store = Fake(listOf(old))
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft.copy(id = UUID.randomUUID()))).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Finish(old)).confirmedId)
        assertEquals(listOf(old), store.rows)
        store.rows = listOf(old, old.copy(id = "other-open"))
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertEquals(0, store.creates + store.finishes)
    }
    @Test fun failedOrAmbiguousCommitDoesNotRetryAndPersistedOpenBlocksNewCreation() = runBlocking {
        val store = Fake().apply { deny = true }
        assertTrue(runCatching { runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)) }.isFailure)
        assertTrue(store.rows.isEmpty())
        assertEquals(1, store.creates)
        store.deny = false
        store.ambiguousCommit = true
        assertTrue(runCatching { runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)) }.isFailure)
        assertEquals(2, store.creates)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft.copy(id = UUID.randomUUID()))).confirmedId)
        assertEquals(2, store.creates)
        assertEquals(1, store.rows.size)
    }
    @Test fun receiptWithoutMatchingReadbackIsNeverConfirmed() = runBlocking {
        val store = Fake().apply { staleRead = true }
        assertNull(runOrdinaryDiaryOperation(store, DiaryOperation.Create(draft)).confirmedId)
        assertEquals(1, store.creates)
        assertEquals(1, store.rows.size)
    }
}
