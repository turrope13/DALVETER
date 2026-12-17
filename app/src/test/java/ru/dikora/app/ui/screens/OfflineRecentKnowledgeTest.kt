package ru.dikora.app.ui.screens

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgePersonalLoadResult
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineRecentKnowledgeTest {
    @Test fun missingArchivedWithdrawnAndOnlineOnlyIdsCannotConsumeOfflineRecentSlots() {
        val original = listOf(
            personal("retired-id", 1000), personal("archived", 900), personal("withdrawn", 800),
            personal("online-only", 700), personal("valid-first", 400, favorite = true),
            personal("valid-second", 300), personal("valid-third", 200), personal("valid-fourth", 100)
        )
        val articles = listOf(article("archived").copy(isArchived = true),
            article("withdrawn").copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN),
            article("online-only").copy(isOfflineAvailable = false),
            article("valid-first"), article("valid-second"), article("valid-third"), article("valid-fourth"))
        withStored(original) { reopened ->
            val selected = selectOfflineRecentKnowledge(articles, reopened)
            assertEquals(listOf("valid-first", "valid-second", "valid-third"), selected.map { it.article.id })
            assertEquals(original.subList(4, 7), selected.map { it.personal })
        }
    }

    @Test fun validEqualTimestampsKeepPreviousOrderAndUnviewedIsNotRecent() {
        val records = listOf(personal("b", 200), personal("a", 200), personal("not-viewed", null),
            personal("newer", 300), personal("older", 100))
        withStored(records) { reopened ->
            val rows = selectOfflineRecentKnowledge(records.map { article(it.articleId) }, reopened)
            assertEquals(listOf("newer", "b", "a"), rows.map { it.article.id })
        }
    }

    private fun withStored(records: List<KnowledgePersonalRecord>, check: (List<KnowledgePersonalRecord>) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("synthetic-offline-recent-test", Context.MODE_PRIVATE)
        val storage = SharedPreferencesKnowledgePersonalStorage(prefs)
        assertEquals(KnowledgeWriteResult.Updated, storage.update { records })
        val reopened = SharedPreferencesKnowledgePersonalStorage(prefs)
        val stored = (reopened.load() as KnowledgePersonalLoadResult.Success).records
        assertEquals(records, stored)
        check(stored)
        assertEquals(records, (reopened.load() as KnowledgePersonalLoadResult.Success).records)
    }

    private fun personal(id: String, time: Long?, favorite: Boolean = false) =
        KnowledgePersonalRecord(articleId = id, isFavorite = favorite, note = "Условная заметка", lastViewedAt = time)

    private fun article(id: String) = KnowledgeArticle(
        id = id, title = id, category = KnowledgeCategory.FISH,
        summary = "Синтетическая статья", body = "Тестовый текст", imageAssetPath = null,
        regionalNotes = "", seasonalNotes = "", sourceTitle = "Тест",
        sourceUrl = null, sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION,
        verifiedAt = null, isOfflineAvailable = true, catalogRevision = 1
    )
}
