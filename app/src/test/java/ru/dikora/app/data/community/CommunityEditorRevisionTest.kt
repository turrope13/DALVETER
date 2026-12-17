package ru.dikora.app.data.community

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityEditorRevisionTest {
    private val original = CommunityDraft(id = "fixture-local-note", title = "Локальная заметка",
        body = "Исходный текст", happenedAt = 10L, createdAt = 20L, updatedAt = 30L)
    private val photoStore = CommunityPhotoStore(ApplicationProvider.getApplicationContext<Context>())

    @Test fun uncertainLocalAttemptThenNewerConfirmedEditCannotBeOverwrittenByOldOpenEditor() {
        val storage = FixtureStorage(original)
        val editor = CommunityRepository(storage, photoStore)
        val secondEditor = CommunityRepository(storage, photoStore)
        val baseline = CommunityEditorDraftBaseline(original.id, original)
        val typed = original.copy(body = "Не подтверждённая правка первого редактора")
        storage.rejectNext = true
        val failed = editor.saveEditorDraft(typed, baseline.committed)
        assertTrue((failed as CommunityWriteResult.Failure).uncertain)
        assertNull(baseline.observeConfirmed(failed))
        assertEquals(original, baseline.committed)

        val savedElsewhere = secondEditor.saveEditorDraft(original.copy(body = "Новая подтверждённая версия"), original)
            as CommunityWriteResult.Saved
        assertTrue(savedElsewhere.snapshot.drafts.single().updatedAt > original.updatedAt)
        val retry = editor.saveEditorDraft(typed, baseline.committed)
        assertTrue("A still-open stale editor must not replace a newer confirmed local row", retry is CommunityWriteResult.Failure)
        assertEquals(savedElsewhere.snapshot, storage.snapshot)
    }

    @Test fun equalTimestampDoesNotMakeDifferentContentTheExpectedRevision() {
        val other = original.copy(body = "Изменено при том же времени")
        val storage = FixtureStorage(other)
        val repository = CommunityRepository(storage, photoStore)
        val result = repository.saveEditorDraft(original.copy(body = "Старый черновик"), original)
        assertTrue("Timestamp alone cannot establish the original content", result is CommunityWriteResult.Failure)
        assertEquals(listOf(other), storage.snapshot.drafts)
    }

    @Test fun aSessionMayAdvanceOnlyToItsOwnConfirmedUniqueDraft() {
        val storage = FixtureStorage(null)
        val repository = CommunityRepository(storage, photoStore)
        val baseline = CommunityEditorDraftBaseline(original.id, null)
        val first = repository.saveEditorDraft(original, baseline.committed)
        val confirmed = checkNotNull(baseline.observeConfirmed(first))
        assertEquals(original.id, confirmed.id)
        assertNull(baseline.observeConfirmed(CommunityWriteResult.Saved(CommunitySnapshot(
            drafts = listOf(original.copy(id = "different-editor"))
        ))))
        assertEquals(confirmed, baseline.committed)
        val next = repository.saveEditorDraft(confirmed.copy(body = "Своя следующая правка"), baseline.committed)
        val newest = checkNotNull(baseline.observeConfirmed(next))
        assertEquals("Своя следующая правка", newest.body)
        assertTrue(newest.updatedAt > confirmed.updatedAt)
    }

    private class FixtureStorage(description: CommunityDraft?) : CommunityStorage {
        var snapshot = CommunitySnapshot(drafts = listOfNotNull(description))
        var rejectNext = false
        override fun load() = CommunityLoadResult.Success(snapshot)
        override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
            if (rejectNext) {
                rejectNext = false
                return CommunityWriteResult.Failure("Синтетическое неподтвержденное сохранение", uncertain = true)
            }
            return try {
                snapshot = transform(snapshot)
                CommunityWriteResult.Saved(snapshot)
            } catch (rejected: IllegalArgumentException) {
                CommunityWriteResult.Failure(rejected.message.orEmpty())
            }
        }
    }
}
