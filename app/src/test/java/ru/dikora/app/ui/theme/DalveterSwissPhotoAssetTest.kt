package ru.dikora.app.ui.theme

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterSwissPhotoAssetTest {
    @Test fun exactOriginalReferencePhotosDecodeWithCorrectDimensionsAndTransparency() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val path = "images/dalveter/swiss"
        val files = context.assets.list(path).orEmpty().filter { it.endsWith(".webp") }.toSet()
        val originals = setOf("weather_panorama.webp", "community_hikers.webp")
        val nestedRelative = "community/forest.webp"
        // Android lists direct names; Robolectric 4.16.1/API 34 exposes regular
        // nested ZIP entries as relative paths. Accept only these two exact lists.
        assertEquals(originals, files - nestedRelative)
        assertTrue(files == originals || files == originals + nestedRelative)
        assertEquals(setOf("forest.webp", "manifest.json"),
            context.assets.list("$path/community").orEmpty().toSet())
        val expected = mapOf(
            "weather_panorama.webp" to Triple("7d720968ce06991e093f1944f62883a1b3dc304319f2a1ffe8cd6b62f92af442",852,407),
            "community_hikers.webp" to Triple("b8d8fb5139374632ac6955568fe7e5011ac010e25a6766822902779ce7874e73",602,433)
        )
        expected.forEach { (name, spec) ->
            val bytes = context.assets.open("$path/$name").use { it.readBytes() }
            assertTrue(bytes.size <= 150_000)
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertEquals(spec.first, digest)
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
            try {
                assertEquals(spec.second, bitmap.width)
                assertEquals(spec.third, bitmap.height)
                val center = Color.alpha(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2))
                assertEquals(255, center)
                if (name == "community_hikers.webp") {
                    assertEquals(0, Color.alpha(bitmap.getPixel(10, 10)))
                    assertEquals(0, Color.alpha(bitmap.getPixel(100, 36)))
                    assertEquals(255, Color.alpha(bitmap.getPixel(590, 30)))
                } else assertEquals(255, Color.alpha(bitmap.getPixel(10, 10)))
            } finally { bitmap.recycle() }
        }
        println("SWISS_REFERENCE_ASSETS_OK exact=2")
        val manifestBytes = context.assets.open("$path/community/manifest.json").use { it.readBytes() }
        val manifestDigest = MessageDigest.getInstance("SHA-256").digest(manifestBytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("63c4e5236bf45491edae54b934d7dc6ad8d8277fbd932ad211bcc68bd68eab69", manifestDigest)
        val manifest = org.json.JSONObject(manifestBytes.toString(Charsets.UTF_8))
        assertEquals("forest.webp", manifest.getString("file"))
        assertEquals("CC0-1.0", manifest.getString("license"))
        assertEquals(189028, manifest.getInt("bytes"))
        val forestBytes = context.assets.open("$path/$nestedRelative").use { it.readBytes() }
        assertEquals(189028, forestBytes.size)
        val forestDigest = MessageDigest.getInstance("SHA-256").digest(forestBytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("4c36f3eba10d09757f846c70168e1111438ff7d667330dc9c6994fa68585de51", forestDigest)
        assertEquals(forestDigest, manifest.getString("sha256"))
        val forest = requireNotNull(BitmapFactory.decodeByteArray(forestBytes, 0, forestBytes.size))
        try {
            assertEquals(1400, forest.width)
            assertEquals(937, forest.height)
            assertEquals(255, Color.alpha(forest.getPixel(forest.width / 2, forest.height / 2)))
            assertEquals(255, Color.alpha(forest.getPixel(10, 10)))
        } finally { forest.recycle() }
        println("SWISS_NESTED_FOREST_OK exact=1")
    }
}
