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
        assertEquals(61, catalog.revision)
        val covers = catalog.articles.filter { !it.imageAssetPath.isNullOrBlank() }
        assertEquals(591, covers.size)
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
                "insects-two-spot" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "mammal-caspian-seal" -> assertEquals("CC-BY-4.0", photo.license)
                "mammal-asian-black-bear" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "bird-white-headed-duck" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "ru-gbif-2495414" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "ru-gbif-5229167" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "fish-zander" -> {
                    assertEquals("PUBLIC-DOMAIN", photo.license)
                    assertEquals("eLNuko", photo.author)
                }
                "insects-small-tortoiseshell" -> assertEquals("CC-BY-SA-3.0", photo.license)
                "insects-german-wasp" -> assertEquals("CC-BY-SA-4.0", photo.license)
                "fish-baikal-omul" -> assertEquals("CC0-1.0", photo.license)
                "bird-whooper-swan" -> assertTrue(photo.description.contains("тундровые лебеди"))
                "plants-dandelion" -> assertTrue(photo.description.contains("Стрекоза"))
            }
        }
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, covers.first().id,
            requireNotNull(covers.last().imageAssetPath)).photos.isEmpty())
    }
}
