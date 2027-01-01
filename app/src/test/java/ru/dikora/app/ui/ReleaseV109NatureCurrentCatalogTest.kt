package ru.dikora.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.reviewedNatureEntriesForCurrentCatalog
import ru.dikora.app.ui.screens.reviewedNatureIds

/** Synthetic catalogue revisions test eligibility only; no new content is admitted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseV109NatureCurrentCatalogTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun catalog() = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
    private fun active(bundled: KnowledgeCatalog): List<KnowledgeEntry> = bundled.articles.map {
        KnowledgeEntry(it.copy(catalogRevision = 62), KnowledgePersonalRecord(it.id, isFavorite = true, note = "PRIVATE_TEST"))
    }

    @Test fun revisionBumpAloneRetainsExactlyTheImmutableReviewedProjection() {
        val bundled = catalog()
        val rows = reviewedNatureEntriesForCurrentCatalog(bundled, KnowledgeLoadResult.Success(active(bundled), 62))
        assertEquals(reviewedNatureIds, rows.map { it.article.id }.toSet())
        assertEquals(25, rows.size)
        assertTrue(rows.all { it.personal == KnowledgePersonalRecord(it.article.id) })
        assertEquals(61, bundled.revision)
    }

    @Test fun changedWithdrawnMissingAndAmbiguousRowsNeverDisplayTheOldProjection() {
        val bundled = catalog()
        val removed = setOf("fungi-porcini", "seasonal-winter-daylight", "plants-pine", "plants-silver-birch")
        val revised = active(bundled).filterNot { it.article.id == "plants-pine" }.map { row ->
            when(row.article.id) {
                "fungi-porcini" -> row.copy(article = row.article.copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN))
                "seasonal-winter-daylight" -> row.copy(article = row.article.copy(body = "UNREVIEWED_TEST"))
                else -> row
            }
        }
        val duplicate = revised.single { it.article.id == "plants-silver-birch" }
        val rows = reviewedNatureEntriesForCurrentCatalog(bundled, KnowledgeLoadResult.Success(revised + duplicate, 62))
        assertEquals(reviewedNatureIds - removed, rows.map { it.article.id }.toSet())
        assertEquals(21, rows.size)
        assertTrue(rows.none { it.article.id in removed || "UNREVIEWED_TEST" in it.article.toString() })
        assertTrue(rows.all { it.personal == KnowledgePersonalRecord(it.article.id) })
    }

    @Test fun failureOrUnconfirmedCatalogueCannotReExposeWithdrawnBundledRows() {
        val bundled = catalog()
        assertTrue(runCatching {
            reviewedNatureEntriesForCurrentCatalog(bundled, KnowledgeLoadResult.Failure("TEST"))
        }.isFailure)
        assertTrue(runCatching {
            reviewedNatureEntriesForCurrentCatalog(bundled, KnowledgeLoadResult.Success(active(bundled), 62, catalogWarning = "TEST"))
        }.isFailure)
    }
}
