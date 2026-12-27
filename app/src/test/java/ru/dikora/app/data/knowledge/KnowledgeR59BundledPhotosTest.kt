package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeR59BundledPhotosTest {
    @Test fun everyR59CoverResolvesOfflineThroughProductionGallery() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(59, catalog.revision)
        val covers = catalog.articles.filter { !it.imageAssetPath.isNullOrBlank() }
        assertEquals(582, covers.size)
        val paths = mutableSetOf<String>()
        for (article in covers) {
            val path = requireNotNull(article.imageAssetPath)
            assertTrue(article.id, paths.add(path))
            val gallery = BundledKnowledgePhotoCredits.gallery(context, article.id, path)
            assertEquals(article.id, 0, gallery.omittedCount)
            val photo = requireNotNull(gallery.photos.firstOrNull()) { article.id }
            assertEquals(article.id, path, photo.path)
            assertTrue(article.id, photo.author.isNotBlank() && photo.description.isNotBlank())
            when (article.id) {
                "fish-baikal-omul" -> assertEquals("CC0-1.0", photo.license)
                "bird-whooper-swan" -> assertTrue(photo.description.contains("тундровые лебеди"))
                "plants-dandelion" -> assertTrue(photo.description.contains("Стрекоза"))
            }
        }
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, covers.first().id,
            requireNotNull(covers.last().imageAssetPath)).photos.isEmpty())
    }
}
