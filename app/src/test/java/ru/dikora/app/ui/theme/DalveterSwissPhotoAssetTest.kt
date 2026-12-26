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
        assertEquals(setOf("weather_panorama.webp", "community_hikers.webp"), files)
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
    }
}
