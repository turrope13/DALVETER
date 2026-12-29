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
    @Test fun v107SixSpeciesHaveRealAdditionalVerifiedPhotos() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val byId = catalog.articles.associateBy { it.id }
        val expected = mapOf("fish-perch-eu" to 2, "fish-amur-pike" to 3, "birds-snipe" to 2,
            "bird-mallard" to 2, "mammals-wild-boar" to 2, "mammal-moose" to 2)
        val paths = mutableSetOf<String>()
        for ((id, count) in expected) {
            val cover = requireNotNull(byId.getValue(id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, id, cover)
            assertEquals(id, count, gallery.photos.size)
            assertEquals(id, 0, gallery.omittedCount)
            assertEquals(id, cover, gallery.photos.first().path)
            for (photo in gallery.photos) {
                assertTrue(id, paths.add(photo.path))
                assertTrue(id, photo.author.isNotBlank() && photo.licenseUrl.isNotBlank() && photo.source.isNotBlank())
            }
        }
        assertEquals(13, paths.size)
    }

    @Test fun v108AdditionalFishGalleriesHaveVerifiedDistinctImages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val expected = mapOf("fish-pike" to 3, "fish-zander" to 2, "fish-bream" to 3)
        val paths = mutableSetOf<String>()
        for ((id, count) in expected) {
            val cover = requireNotNull(articles.getValue(id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, id, cover)
            assertEquals(id, count, gallery.photos.size)
            assertEquals(id, 0, gallery.omittedCount)
            assertEquals(id, cover, gallery.photos.first().path)
            gallery.photos.forEach { assertTrue(id, paths.add(it.path)) }
        }
        assertEquals(8, paths.size)
    }

    @Test fun v110ThreeSpeciesHaveThreeVerifiedDistinctGalleryPhotos() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val expected = mapOf("fish-tench" to listOf("CC-BY-SA-3.0", "CC-BY-2.5"),
            "fish-burbot" to listOf("Public-domain", "CC-BY-SA-3.0"),
            "mammals-squirrel" to listOf("CC-BY-SA-4.0", "CC-BY-4.0"))
        val paths = mutableSetOf<String>()
        for ((id, extraLicenses) in expected) {
            val cover = requireNotNull(articles.getValue(id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, id, cover)
            assertEquals(id, 3, gallery.photos.size)
            assertEquals(id, 0, gallery.omittedCount)
            assertEquals(id, cover, gallery.photos.first().path)
            assertEquals(id, extraLicenses.map { it.uppercase() }, gallery.photos.drop(1).map { it.license.uppercase() })
            gallery.photos.forEach { photo ->
                assertTrue(id, paths.add(photo.path))
                assertTrue(id, photo.author.isNotBlank() && photo.licenseUrl.isNotBlank() && photo.source.isNotBlank())
            }
        }
        assertEquals(9, paths.size)
    }

    @Test fun v111ThreeSpeciesHaveThreeVerifiedDistinctGalleryPhotos() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val expected = mapOf(
            "fish-grayling" to listOf(
                Triple("Liquid Art", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Grayling_Underwater_(Thymallus_Thymallus).jpg"),
                Triple("High Plains Grifter", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Grayling_Thymallus_thymallus.JPG")),
            "fish-rudd" to listOf(
                Triple("Iidkk", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Common_rudd_wroclaw_zoo.jpg"),
                Triple("Emőke Dénes", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Hal_-_Scardinius_erythrophthalmus_-_1.jpg")),
            "mammals-brown-hare" to listOf(
                Triple("Charles J. Sharp", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:European_hare_(Lepus_europaeus)_Marken_2.jpg"),
                Triple("Steve Knight from Halstead, United Kingdom", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:Brown_hare_(Lepus_europaeus)_at_Abberton_Reservoir_-_Explored_%5E38_-_Flickr_-_kitmasterbloke.jpg")))
        val paths = mutableSetOf<String>()
        for ((id, extra) in expected) {
            val cover = requireNotNull(articles.getValue(id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, id, cover)
            assertEquals(id, 3, gallery.photos.size)
            assertEquals(id, 0, gallery.omittedCount)
            assertEquals(id, cover, gallery.photos.first().path)
            assertEquals(id, extra, gallery.photos.drop(1).map { Triple(it.author, it.license, it.source) })
            gallery.photos.forEach { photo ->
                assertTrue(id, paths.add(photo.path))
                assertTrue(id, photo.licenseUrl.isNotBlank() && photo.description.isNotBlank())
            }
        }
        assertEquals(9, paths.size)
    }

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
