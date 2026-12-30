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
        val expected = mapOf("fish-perch-eu" to 3, "fish-amur-pike" to 3, "birds-snipe" to 3,
            "bird-mallard" to 3, "mammals-wild-boar" to 3, "mammal-moose" to 3)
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
        assertEquals(18, paths.size)
    }

    @Test fun v108AdditionalFishGalleriesHaveVerifiedDistinctImages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val expected = mapOf("fish-pike" to 3, "fish-zander" to 3, "fish-bream" to 3)
        val paths = mutableSetOf<String>()
        for ((id, count) in expected) {
            val cover = requireNotNull(articles.getValue(id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, id, cover)
            assertEquals(id, count, gallery.photos.size)
            assertEquals(id, 0, gallery.omittedCount)
            assertEquals(id, cover, gallery.photos.first().path)
            gallery.photos.forEach { assertTrue(id, paths.add(it.path)) }
        }
        assertEquals(9, paths.size)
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

    @Test fun v119SixThirdPhotosKeepOriginalOrderAndExactCredits() {
        data class Admission(val id: String, val hashes: List<String>, val author: String, val license: String, val source: String)
        val expected = listOf(
            Admission("mammal-moose", listOf("8a917abef5f2d0cd29a3f918a67e13c7fa7f1c1c0f4fd91804b10ece8a58da58", "1155c91fa7962d0a6a3bbad1671a1ee88c8ffadf827834c2beb454631f911237", "88d2a482d7be61327dc6cb07f9c5aa6b8592fba703afee7f4468ec443fe82eef"), "Anders Henrikson", "CC-BY-2.0", "https://commons.wikimedia.org/wiki/File:G%C3%A5rdsj%C3%B6_%C3%A4lgpark_2014_(14046966758).jpg"),
            Admission("bird-mallard", listOf("b49e156b731f3405baec7aefa554b3cdf917216143a33fd52af46094a7409f28", "e3f12a79850a45aa57b14b3626bfa31ec3ab34fb06766afcc3bc3ae7bd7447d3", "c360fc902593f988c005534ab34e8266d58d89f0468f01bd1939030fbfb3d245"), "Michael Gäbler", "CC-BY-3.0", "https://commons.wikimedia.org/wiki/File:Anas_platyrhynchos_female_(Linnaeus_1758).jpg"),
            Admission("mammals-wild-boar", listOf("3670955bd34ff156c28364dcfd491833289f1421ab20068d71ea5292603937ad", "abae0a812ac63598fa509f45e6929cac6c7a31d3521d0ea28471fcb91efc69e4", "45ecf8dcdf97482ae86599225242ac4eb1dd52725187602c690b77450fa08836"), "Flocci Nivis", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:20190716_Sus_scrofa_01.jpg"),
            Admission("birds-snipe", listOf("8b855614b3627c37500a6417908280bd5b734855b516da0e61b5868cfd88eaa3", "a8c0e0cd4919dcbe5cd3cd51e93d7e305949dbd1b7ed838fc3af4fbd02fd15e0", "e2764b2d223b5347f0476571325875b42a9d808f4843f2206237dd5c96651aa8"), "Axel Kristinsson", "CC-BY-2.0", "https://commons.wikimedia.org/wiki/File:Common_Snipe_(3678485258).jpg"),
            Admission("fish-perch-eu", listOf("c4de466721ecd32e60bd09505391025d75ffd9d965fca0623913d9eb1b0e8a6b", "bc0766c7590cdccd66595093380d46718d84e00b528a4a7d3fd46930c9e1c55d", "62becb0fef9491df3bddf0748bc67bb5f320d62f6e2cbfb3445d6df7321395fa"), "Gilles San Martin", "CC-BY-SA-2.0", "https://commons.wikimedia.org/wiki/File:Perca_fluviatilis_-_Perche_commune_-_European_perch.jpg"),
            Admission("fish-zander", listOf("62d1b2cd6b6cd86bbe4376946dfab54a8076ba5b1bfa6270f62e5b20cc02fbba", "eda7ae57bd1c51fb95b94d88739431978242aa93d83e90d91319895618492389", "8418c13157335a7cde5f165e4b6df93dfb29f546b1545a516963e9b8e5ada01f"), "Emőke Dénes", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Hal_-_Sander_lucioperca_-_1.jpg"),
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val paths = mutableSetOf<String>()
        for (row in expected) {
            val cover = requireNotNull(articles.getValue(row.id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, row.id, cover)
            assertEquals(row.id, 3, gallery.photos.size)
            assertEquals(row.id, 0, gallery.omittedCount)
            assertEquals(row.id, cover, gallery.photos.first().path)
            assertEquals(row.id, row.hashes.map { "knowledge/photos/$it.webp" }, gallery.photos.map { it.path })
            val third = gallery.photos.last()
            assertEquals(row.id, Triple(row.author, row.license, row.source), Triple(third.author, third.license, third.source))
            val grant = if (row.license.startsWith("CC-BY-SA")) "by-sa" else "by"
            assertEquals(row.id, "https://creativecommons.org/licenses/$grant/${row.license.substringAfterLast('-')}", third.licenseUrl)
            assertTrue(row.id, third.description.isNotBlank() && third.transformations.isNotBlank())
            gallery.photos.forEach { assertTrue(row.id, paths.add(it.path)) }
        }
        assertEquals(18, paths.size)
    }

    @Test fun v120ThreeCommonSpeciesHaveTwoAdditionalDistinctVerifiedPhotos() {
        data class Admission(val id: String, val hashes: List<String>, val credits: List<Triple<String, String, String>>)
        val expected = listOf(
            Admission("mammal-red-fox", listOf("7b99a0ff00cae38033c1d46e10a55419165ec164149d1b7db44340749ca0e7da", "e78b4e6749fbcb6a32c1f7862f0aaf38c443db83cc43dc1ab37f8a30b3979d4c", "894b24097480cd9be0b874b1befb5f058a5aa82dd0239688440ce0ce21dcfa97"), listOf(Triple("Bouke ten Cate", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:Rode_vos_-_red_fox_-_Vulpes_vulpes.jpg"), Triple("Jerzy Strzelecki", "CC-BY-3.0", "https://commons.wikimedia.org/wiki/File:Vulpes_vulpes,_Lodz(Poland)(js).jpg"))),
            Admission("mammal-eurasian-lynx", listOf("d0ed9e7f3e9c12553c84889a095e96565ee6be7224f40c03515abf377b9d3ae8", "65f05fbae531972127ffd21fc1882d5831f33b8f191e2d27517787bb59925496", "56cff1afb5de6745b86c089cfa5717ec506ff575a630b67a42df3fadf5dd71d1"), listOf(Triple("Philipp Speck", "CC-BY-SA-3.0", "https://commons.wikimedia.org/wiki/File:Lynx-lynx.jpg"), Triple("Nicolas BALDECK (MediAtta)", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Male_Lynx_lynx_resting_in_tree.jpg"))),
            Admission("fish-roach", listOf("efd8f6f221523b6c6a20aecbffcf941fe1b9405d4f745cd1f4370f203e7a0f03", "b68e9663fc69ae0aa7d836acfd3d9e9a608546fca5a1e567559bdbe0be645166", "f793a051a7d98550457715d6950ebee616856b95a4853a4227da2c76674e5320"), listOf(Triple("George Chernilevsky", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:Rutilus_rutilus_2022_G1.jpg"), Triple("kallerna", "CC-BY-SA-3.0", "https://commons.wikimedia.org/wiki/File:Common_Roach.JPG"))),
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val paths = mutableSetOf<String>()
        for (row in expected) {
            val cover = requireNotNull(articles.getValue(row.id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, row.id, cover)
            assertEquals(row.id, 3, gallery.photos.size)
            assertEquals(row.id, 0, gallery.omittedCount)
            assertEquals(row.id, cover, gallery.photos.first().path)
            assertEquals(row.id, row.hashes.map { "knowledge/photos/$it.webp" }, gallery.photos.map { it.path })
            assertEquals(row.id, row.credits, gallery.photos.drop(1).map { Triple(it.author, it.license, it.source) })
            for (photo in gallery.photos.drop(1)) {
                val grant = if (photo.license.startsWith("CC-BY-SA")) "by-sa" else "by"
                assertEquals(row.id, "https://creativecommons.org/licenses/$grant/${photo.license.substringAfterLast('-')}", photo.licenseUrl)
                assertTrue(row.id, photo.description.isNotBlank() && photo.transformations.isNotBlank())
            }
            gallery.photos.forEach { assertTrue(row.id, paths.add(it.path)) }
        }
        assertEquals(9, paths.size)
    }

    @Test fun v122RuffCrucianAndGreatTitHaveTwoAdditionalDistinctVerifiedPhotos() {
        data class Admission(val id: String, val hashes: List<String>, val credits: List<Triple<String, String, String>>)
        val expected = listOf(
            Admission("fish-ruff", listOf("a2841ff4216657b9cd7ca55840d336441cb3b996a524d836bbd99cbe0871fa7b", "5b42ea09135ab3febcc7aa3dced23948948668037d52c24c533217f88c6e8381", "e9a1bc349f9929b7ffb0d12e9c1314d5c06a387a4817fcdfdc4982471d69d2cf"), listOf(Triple("Gilles San Martin", "CC-BY-SA-2.0", "https://commons.wikimedia.org/wiki/File:Gymnocephalus_cernua.jpg"), Triple("G.Garitan", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Aquarium_nanCy_1005836.jpg"))),
            Admission("fish-crucian", listOf("2c973efb6f500066f266c553ba74e27314d1474a3f80a002852dd9f57b52aa13", "329e5425d20381899abb8f917aa5784b2f541ecca40dfc92db8f5e8444198874", "a5cbceb9ec997b55bf3afa3111985d37d7d9fbc77ad6d49c56b5c7b8845af0d9"), listOf(Triple("Emőke Dénes", "CC-BY-SA-4.0", "https://commons.wikimedia.org/wiki/File:Hal_-_Carassius_carassius_-_1.jpg"), Triple("Piet Spaans (Viridiflavus)", "CC-BY-SA-3.0", "https://commons.wikimedia.org/wiki/File:CarassiusCarassiusJuvenile.JPG"))),
            Admission("birds-great-tit", listOf("42d0d54ff443d49c22c7c61bed2cb94fb9e18cedad4ef81960823ff4f00f8220", "2ab6ea87d8199e8973080c17dfd4e295351481986450203553c49c090f188059", "e95564cad24bab96ce364adb57b2a5faad56e02ec712d8dffc1c35533b6aa3c9"), listOf(Triple("NovargThree", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:Great_Tit_(Parus_Major).jpg"), Triple("TRinaud", "CC-BY-4.0", "https://commons.wikimedia.org/wiki/File:Great_tit_(Parus_major)_2022_2.jpg"))),
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val articles = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles.associateBy { it.id }
        val paths = mutableSetOf<String>()
        for (row in expected) {
            val cover = requireNotNull(articles.getValue(row.id).imageAssetPath)
            val gallery = BundledKnowledgePhotoCredits.gallery(context, row.id, cover)
            assertEquals(row.id, 3, gallery.photos.size)
            assertEquals(row.id, 0, gallery.omittedCount)
            assertEquals(row.id, cover, gallery.photos.first().path)
            assertEquals(row.id, row.hashes.map { "knowledge/photos/$it.webp" }, gallery.photos.map { it.path })
            assertEquals(row.id, row.credits, gallery.photos.drop(1).map { Triple(it.author, it.license, it.source) })
            for (photo in gallery.photos.drop(1)) {
                val grant = if (photo.license.startsWith("CC-BY-SA")) "by-sa" else "by"
                assertEquals(row.id, "https://creativecommons.org/licenses/$grant/${photo.license.substringAfterLast('-')}", photo.licenseUrl)
                assertTrue(row.id, photo.description.isNotBlank() && photo.transformations.isNotBlank())
            }
            gallery.photos.forEach { assertTrue(row.id, paths.add(it.path)) }
        }
        assertEquals(9, paths.size)
    }
}
