package ru.dikora.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.R

/** Evidence for the bundled static weights in the native Android host renderer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterStaticTypographyTest {
    @Test fun headingAndBodyWeightsLoadAndIncreaseInk() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val families = listOf(
            listOf(R.font.dalveter_heading_400, R.font.dalveter_heading_500, R.font.dalveter_heading_600, R.font.dalveter_heading_700),
            listOf(R.font.dalveter_body_400, R.font.dalveter_body_500, R.font.dalveter_body_600, R.font.dalveter_body_700)
        )
        for (family in families) {
            val ink = family.mapIndexed { index, id ->
                val font = context.resources.getFont(id)
                assertEquals(400 + index * 100, font.weight)
                val bitmap = Bitmap.createBitmap(900, 130, Bitmap.Config.ARGB_8888)
                try {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = font
                        color = Color.BLACK
                        textSize = 44f
                    }
                    val label = "Инструменты · Мои планы"
                    assertTrue(paint.measureText(label) < 880f)
                    Canvas(bitmap).drawText(label, 10f, 90f, paint)
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    pixels.sumOf { Color.alpha(it).toLong() }
                } finally { bitmap.recycle() }
            }
            assertTrue("Each static weight must render heavier than the previous one: $ink",
                ink.zipWithNext().all { (lighter, heavier) -> heavier > lighter })
        }
    }
}
