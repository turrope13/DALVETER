package ru.dikora.app.data.knowledge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exact R58 public asset decode; does not establish author, license, or species identity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeR58FullPhotoDecodeTest {
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun allDeclaredR58PhotosDecodeNativePixelsAndMatchPinnedManifest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedBytes = requireNotNull(javaClass.getResourceAsStream("/r58-native-photo-manifest.tsv")) {
            "Missing exact report-derived manifest fixture"
        }.use { it.readBytes() }
        assertEquals(57_421, expectedBytes.size)
        val manifestHash = sha(expectedBytes)
        assertEquals("f108f655570a5858fbd2a33d7a60637477e5c63bf9ae2f84f57f6de23a2348d2", manifestHash)
        val expected = expectedBytes.toString(Charsets.US_ASCII).trimEnd('\n').lines()
        assertEquals(582, expected.size)

        val catalogBytes = context.assets.open(AssetKnowledgeCatalogProvider.CATALOG_ASSET).use { it.readBytes() }
        assertEquals(2_073_673, catalogBytes.size)
        assertEquals("54bad6cb2a879648d4d81584fa5c14e499c42fff8e877007900f0c84ee81c19f", sha(catalogBytes))
        val creditBytes = context.assets.open("knowledge/photo-credits.json").use { it.readBytes() }
        assertEquals(487_278, creditBytes.size)
        assertEquals("8187acd6e8207f757b5cdae736fcb1cf50982ebb455fe8b439e6b1345f4e901b", sha(creditBytes))

        val catalogue = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        assertEquals(58, catalogue.revision)
        assertEquals(1000, catalogue.articles.size)
        assertEquals(999, catalogue.articles.count { !it.isArchived })
        assertEquals(1000, catalogue.articles.map { it.id }.toSet().size)
        val articles = catalogue.articles.associateBy { it.id }
        val bindings = catalogue.articles.filter { it.imageAssetPath != null }.map { it.id }.toSet()
        assertEquals(582, bindings.size)
        val credits = JSONObject(creditBytes.toString(Charsets.UTF_8))
        val creditIds = credits.keys().asSequence().toSet()
        assertEquals(bindings, creditIds)
        val filenames = requireNotNull(context.assets.list("knowledge/photos")).toSet()
        assertEquals(582, filenames.size)

        val ids = mutableSetOf<String>()
        val digests = mutableSetOf<String>()
        var bytes = 0L
        var decoded = 0
        var pixelSamples = 0
        var visibleNonzeroPhotos = 0
        var multicolorVisiblePhotos = 0
        var opaqueSampledPhotos = 0
        for (line in expected) {
            val fields = line.split('\t')
            assertEquals(5, fields.size)
            val (id, hash, byteText, widthText, heightText) = fields
            assertTrue(id, ids.add(id))
            assertTrue(id, digests.add(hash))
            assertTrue(id, hash.matches(Regex("[a-f0-9]{64}")))
            val size = byteText.toInt()
            val width = widthText.toInt()
            val height = heightText.toInt()
            assertTrue(id, size in 1..500_000 && width in 1..1200 && height in 1..1200)
            val path = "knowledge/photos/$hash.webp"
            val article = requireNotNull(articles[id]) { "Missing article: $id" }
            assertEquals(id, path, article.imageAssetPath)
            val credit = credits.getJSONObject(id)
            assertEquals(id, path, credit.getString("assetPath"))
            assertEquals(id, hash, credit.getString("sha256"))
            assertTrue(id, "$hash.webp" in filenames)

            val raw = context.assets.open(path).use { it.readBytes() }
            assertEquals(id, size, raw.size)
            assertEquals(id, hash, sha(raw))
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            assertEquals(id, width, bounds.outWidth)
            assertEquals(id, height, bounds.outHeight)

            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(raw, 0, raw.size, options)) {
                "Native decode returned null: $id"
            }
            try {
                assertEquals(id, width, bitmap.width)
                assertEquals(id, height, bitmap.height)
                val visibleColors = mutableSetOf<Int>()
                var hasVisibleNonzero = false
                var hasOpaque = false
                for (gy in 0..6) {
                    for (gx in 0..6) {
                        val pixel = bitmap.getPixel((width - 1) * gx / 6, (height - 1) * gy / 6)
                        val alpha = Color.alpha(pixel)
                        val rgb = pixel and 0x00ffffff
                        if (alpha > 0) {
                            visibleColors.add(rgb)
                            if (rgb != 0) hasVisibleNonzero = true
                        }
                        if (alpha == 255) hasOpaque = true
                        pixelSamples++
                    }
                }
                assertTrue("No sampled visible nonzero color: $id", hasVisibleNonzero)
                assertTrue("No sampled visible color variation: $id", visibleColors.size >= 2)
                visibleNonzeroPhotos++
                multicolorVisiblePhotos++
                if (hasOpaque) opaqueSampledPhotos++
                decoded++
                bytes += raw.size.toLong()
            } finally {
                // At most one full decoded bitmap is held at any time.
                bitmap.recycle()
            }
        }
        assertEquals(bindings, ids)
        assertEquals(creditIds, ids)
        assertEquals(filenames, digests.map { "$it.webp" }.toSet())
        assertEquals(582, digests.size)
        assertEquals(582, decoded)
        assertEquals(60_268_086L, bytes)
        assertEquals(28_518, pixelSamples)
        assertEquals(582, visibleNonzeroPhotos)
        assertEquals(582, multicolorVisiblePhotos)
        println("R58_FULL_NATIVE_WEBP_DECODE photos=$decoded bytes=$bytes pixel_samples=$pixelSamples " +
            "visible_nonzero_photos=$visibleNonzeroPhotos multicolor_visible_photos=$multicolorVisiblePhotos " +
            "opaque_sampled_photos=$opaqueSampledPhotos dimensions_match=true manifest_sha256=$manifestHash " +
            "source_provenance=NOT_TESTED")
    }
}
