package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgePhotoMetadataTest {
    private val digest = "a".repeat(64)
    private fun row(hash: String = digest) = JSONObject()
        .put("assetPath", "knowledge/photos/$hash.webp")
        .put("sha256", hash)
        .put("identityReviewed", true)
        .put("author", "Test author")
        .put("license", "CC-BY-SA-4.0")
        .put("licenseUrl", "https://creativecommons.org/licenses/by-sa/4.0")
        .put("sourceUrl", "https://commons.wikimedia.org/?curid=123")
        .put("originalUrl", "https://upload.wikimedia.org/test.webp")
        .put("description", "Reviewed description")
        .put("transformations", "WebP conversion")

    @Test fun coverMustBelongToRequestedArticleAndMatchItsDigest() {
        val cover = row()
        val root = JSONObject().put("one", cover)
        assertTrue(readKnowledgePhotoGallery(root, "two", cover.getString("assetPath")).photos.isEmpty())
        assertTrue(readKnowledgePhotoGallery(root, "one", "knowledge/photos/other.webp").photos.isEmpty())
        cover.put("sha256", "b".repeat(64))
        assertTrue(readKnowledgePhotoGallery(root, "one", cover.getString("assetPath")).photos.isEmpty())
    }

    @Test fun licenseMustMatchExactSupportedDeedVersion() {
        val invalid = listOf(
            "CC BY-SA 4.0" to "/licenses/by-sa/2.0",
            "CC-BY-BOGUS" to "/licenses/by/..",
            "CC-BY-SA-4.0" to "/licenses/by-sa/999.0",
            "CC-BY-4.0" to "/licenses/by/4.0?"
        )
        for ((label, path) in invalid) {
            val cover = row().put("license", label).put("licenseUrl", "https://creativecommons.org$path")
            assertTrue(label, readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath")).photos.isEmpty())
        }
        for (url in listOf(
            "HTTPS://creativecommons.org/licenses/by/4.0",
            "https://CREATIVECOMMONS.ORG/licenses/by/4.0",
            "https://creativecommons.org:0443/licenses/by/4.0",
            "https://creativecommons.org/licenses/by/%34.0"
        )) {
            val cover = row().put("license", "CC-BY-4.0").put("licenseUrl", url)
            assertTrue(url, readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath")).photos.isEmpty())
        }
        val valid = row().put("license", "CC BY-SA 4.0")
            .put("licenseUrl", "https://creativecommons.org/licenses/by-sa/4.0/deed.en")
        assertEquals(1, readKnowledgePhotoGallery(JSONObject().put("one", valid), "one", valid.getString("assetPath")).photos.size)
    }

    @Test fun licenseUrlLengthFollowsSourceLimit() {
        val prefix = "https://creativecommons.org/licenses/by/4.0/deed."
        val atLimit = prefix + "a".repeat(4096 - prefix.length)
        for ((url, expected) in listOf(atLimit to 1, (atLimit + "a") to 0)) {
            val cover = row().put("license", "CC-BY-4.0").put("licenseUrl", url)
            assertEquals(expected, readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath")).photos.size)
        }
    }

    @Test fun invalidGalleryRowsCannotHideValidAttributedCover() {
        val cover = row()
        val good = row("b".repeat(64))
        val bad = row("c".repeat(64)).put("licenseUrl", "https://example.org/licenses/by-sa/4.0")
        cover.put("gallery", JSONArray().put(bad).put(good).put(row()))
        val gallery = readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath"))
        assertEquals(2, gallery.photos.size)
        assertEquals(2, gallery.omittedCount)
        assertEquals("WebP conversion", gallery.photos.first().transformations)
    }

    @Test fun byteVerificationFailureHidesCoverOrAdditionalPhoto() {
        val cover = row()
        val additional = row("b".repeat(64))
        cover.put("gallery", JSONArray().put(additional))
        val root = JSONObject().put("one", cover)
        val primary = cover.getString("assetPath")
        assertTrue(readKnowledgePhotoGallery(root, "one", primary) { false }.photos.isEmpty())
        val confirmed = readKnowledgePhotoGallery(root, "one", primary) { it.path == primary }
        assertEquals(1, confirmed.photos.size)
        assertEquals(1, confirmed.omittedCount)
    }

    @Test fun galleryCapPreservesOrderAndCountsEveryOmittedRow() {
        val cover = row()
        val additional = JSONArray().put(JSONObject())
        val hashes = (1..40).map { it.toString(16).padStart(64, '0') }
        hashes.forEach { additional.put(row(it)) }
        additional.put(row()).put(JSONObject())
        cover.put("gallery", additional)
        val gallery = readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath"))
        assertEquals(32, gallery.photos.size)
        assertEquals(12, gallery.omittedCount)
        assertEquals(listOf(cover.getString("assetPath")) +
            hashes.take(31).map { "knowledge/photos/$it.webp" }, gallery.photos.map { it.path })
    }

    @Test fun sharedBundledCreditsDoNotReuseCoverAcrossDifferentArticleIdentities() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val article = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles
            .first { it.imageAssetPath?.startsWith("knowledge/photos/") == true }
        val path = requireNotNull(article.imageAssetPath)
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, path).photos.isNotEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, "nonexistent-article", path).photos.isEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, "knowledge/photos/invalid.webp").photos.isEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, path).photos.isNotEmpty())
    }

    @Test fun allBundledPhotosHaveMatchingReviewedAttribution() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = context.assets.open("knowledge/photo-credits.json").bufferedReader().use { JSONObject(it.readText()) }
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        for (article in catalog.articles.filter { it.imageAssetPath?.startsWith("knowledge/photos/") == true }) {
            val gallery = readKnowledgePhotoGallery(root, article.id, requireNotNull(article.imageAssetPath))
            assertTrue(article.id, gallery.photos.isNotEmpty())
            assertEquals(article.id, 0, gallery.omittedCount)
            val row = root.getJSONObject(article.id)
            assertEquals(1 + (row.optJSONArray("gallery")?.length() ?: 0), gallery.photos.size)
        }
    }

    @Test fun bundledVisualsAndPinsDecodeOffline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val names = requireNotNull(context.assets.list("visual"))
        assertTrue(names.isNotEmpty())
        for (name in names) {
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open("visual/$name").use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
            assertTrue(name, options.outWidth in 1..1600 && options.outHeight in 1..1600)
        }
        val pins = listOf("favorite", "parking", "camp", "fishing", "hunting", "flag", "location")
        for (pin in pins) {
            val id = context.resources.getIdentifier("dv_pin_$pin", "drawable", context.packageName)
            assertNotEquals(pin, 0, id)
            assertNotNull(pin, android.graphics.BitmapFactory.decodeResource(context.resources, id))
        }
    }

    @Test fun everyBundledGalleryPassesByteVerification() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        for (article in catalog.articles) {
            val path = article.imageAssetPath ?: continue
            val gallery = BundledKnowledgePhotoCredits.gallery(context, article.id, path)
            assertEquals(article.id, path, gallery.photos.firstOrNull()?.path)
            assertEquals(article.id, 0, gallery.omittedCount)
        }
    }
}
