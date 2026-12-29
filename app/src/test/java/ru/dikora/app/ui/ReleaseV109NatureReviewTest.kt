package ru.dikora.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.reviewedNatureEntries
import ru.dikora.app.ui.screens.reviewedNatureIds
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseV109NatureReviewTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun catalog() = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
    private fun digest(path: String) = context.assets.open(path).use {
        MessageDigest.getInstance("SHA-256").digest(it.readBytes()).joinToString("") { b -> "%02x".format(b) }
    }

    @Test fun exactReviewedEditionAndProjectedContent() {
        assertEquals("2beb5692055a993d5444de725109c02f7a00e54b507e74888d9085dc58f27b19", digest("knowledge/catalog-v1.json"))
        assertEquals("8d727dc1bb17528dd2ac6a3ec28e177b6142bbffc43da7fbb9b61b3fc9edbeb8", digest("knowledge/photo-credits.json"))
        val entries = reviewedNatureEntries(catalog())
        assertEquals(25, entries.size)
        assertEquals(reviewedNatureIds, entries.map { it.article.id }.toSet())
        assertEquals(mapOf(KnowledgeCategory.PLANTS to 6, KnowledgeCategory.FUNGI to 6, KnowledgeCategory.SEASONAL to 13), entries.groupingBy { it.article.category }.eachCount())
        val species = entries.filter { it.article.category != KnowledgeCategory.SEASONAL }
        assertEquals(12, species.size)
        assertTrue(species.all { it.article.body.isEmpty() && it.article.regionalNotes.isEmpty() && it.article.seasonalNotes.isEmpty() && it.article.subjects.isEmpty() && it.article.synonyms.isEmpty() && it.article.relatedIds.isEmpty() && !it.article.imageAssetPath.isNullOrBlank() })
        assertTrue(entries.all { it.article.sourceStatus == KnowledgeSourceStatus.PARTIALLY_VERIFIED && !it.article.isArchived && it.article.isOfflineAvailable })
        assertTrue(entries.all { it.personal == KnowledgePersonalRecord(it.article.id) })
        assertEquals(listOf("fungi-porcini"), searchKnowledge(entries, "белый гриб", KnowledgeCategory.FUNGI).map { it.article.id })
        assertTrue(searchKnowledge(entries, "берёза", KnowledgeCategory.FUNGI).isEmpty())
    }

    @Test fun hiddenBodyIsNotReturnedAndUnreviewedEditionRejected() {
        val original = catalog()
        val fakeBody = "UNREVIEWED_BODY_DO_NOT_SHOW"
        val contaminated = original.copy(articles = original.articles.map { item ->
            if (item.id == "fungi-porcini") item.copy(body = fakeBody, summary = fakeBody, regionalNotes = fakeBody, seasonalNotes = fakeBody, subjects = setOf(fakeBody), synonyms = setOf(fakeBody)) else item
        })
        val projection = reviewedNatureEntries(contaminated)
        assertTrue(projection.none { fakeBody in it.article.toString() })
        assertTrue(projection.none { it.article.id == "fungi-verpa-bohemica" })
        assertTrue(runCatching { reviewedNatureEntries(original.copy(revision = 62)) }.isFailure)
        assertTrue(runCatching { reviewedNatureEntries(original.copy(articles = original.articles.filterNot { it.id == "fungi-porcini" })) }.isFailure)
        assertTrue(runCatching { reviewedNatureEntries(original.copy(articles = original.articles.map { if(it.id == "fungi-porcini") it.copy(isArchived = true) else it })) }.isFailure)
    }
}
