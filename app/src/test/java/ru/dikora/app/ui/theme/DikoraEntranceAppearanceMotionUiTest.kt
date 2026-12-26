package ru.dikora.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Actual existing entrance modifier; synthetic visual host, no map or domain state. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraEntranceAppearanceMotionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val resolver get() = ApplicationProvider.getApplicationContext<Context>().contentResolver
    private var oldScale: String? = null
    private var clicks = 0

    @Before fun rememberScale() {
        oldScale = Settings.Global.getString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE)
    }
    @After fun restoreScale() {
        compose.mainClock.autoAdvance = true
        Settings.Global.putString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, oldScale)
    }

    @Test fun offHasNoStaggerOrTravelEvenWhenSystemAnimationsEnabled() {
        render(AppearanceMotion.OFF, 1f)
        assertPixelsAtExpectedPosition(maxRed = 0)
        assertClickable()
    }

    @Test fun reducedHasNoStaggerOrTravelAndOnlyShallowFade() {
        render(AppearanceMotion.REDUCED, 1f)
        // Sample 48ms into the legacy index=4 delay (160ms). A legacy entrance
        // would still be transparent/displaced; the reduced alpha is at least 0.97.
        assertPixelsAtExpectedPosition(maxRed = 16)
        compose.mainClock.advanceTimeBy(176)
        assertPixelsAtExpectedPosition(maxRed = 0)
        assertClickable()
    }

    @Test fun reducedLayerHasRealShallowMonotonicFadeAndModeChangesDoNotReplay() {
        val mode = mutableStateOf(AppearanceMotion.REDUCED)
        render(mode.value, 1f, selectedMode = mode, directFade = true)
        val target = compose.onNodeWithTag("entrance-target")
        val original = target.getUnclippedBoundsInRoot()
        val initial = samplePixels()
        assertTrue("REDUCED_FADE_VISIBLE initial=$initial", initial[1] in 1..16)
        assertEquals(0, initial[0])
        assertTrue("REDUCED_FADE_BOTTOM initial=$initial", initial[2] in 1..16)
        val frames = mutableListOf(initial[1])
        repeat(12) {
            compose.mainClock.advanceTimeByFrame()
            val frame = samplePixels()
            assertEquals(0, frame[0])
            assertTrue("REDUCED_FADE_FRAME frame=$frame", frame[1] in 0..16 && frame[2] in 0..16)
            assertTrue("REDUCED_FADE_MONOTONIC frames=$frames next=$frame", frame[1] <= frames.last())
            frames.add(frame[1])
            assertEquals(original, target.getUnclippedBoundsInRoot())
        }
        assertEquals("REDUCED_FADE_SETTLED frames=$frames", 0, frames.last())
        compose.runOnIdle { mode.value = AppearanceMotion.OFF }
        compose.mainClock.advanceTimeByFrame()
        assertPixelsAtExpectedPosition(maxRed = 0)
        compose.runOnIdle { mode.value = AppearanceMotion.REDUCED }
        compose.mainClock.advanceTimeBy(48)
        assertPixelsAtExpectedPosition(maxRed = 0)
        assertEquals(original, target.getUnclippedBoundsInRoot())
        assertClickable()
        println("REDUCED_LAYER_FADE_ONCE_OK frames=$frames")
    }

    @Test fun systemPreservesLegacyStaggerAndThenSettles() {
        render(AppearanceMotion.SYSTEM, 1f)
        val first = samplePixels()
        assertEquals(255, first[1])
        assertEquals(255, first[2])
        compose.mainClock.advanceTimeBy(480)
        assertPixelsAtExpectedPosition(maxRed = 0)
        assertClickable()
    }

    @Test fun systemWideZeroScaleStillSnapsReducedMode() {
        render(AppearanceMotion.REDUCED, 0f)
        assertPixelsAtExpectedPosition(maxRed = 0)
        assertClickable()
    }

    private fun render(
        mode: AppearanceMotion,
        scale: Float,
        selectedMode: State<AppearanceMotion>? = null,
        directFade: Boolean = false
    ) {
        assertTrue(Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                val activeMode = selectedMode?.value ?: mode
                DikoraAppearanceTheme(darkTheme = false, appearance = AppearanceSettings(motion = activeMode)) {
                    Box(Modifier.size(width = 160.dp, height = 96.dp).background(Color.White).testTag("entrance-canvas")) {
                        Box(Modifier.offset(x = 8.dp, y = 8.dp).size(48.dp).background(Color.Black))
                        Box(Modifier.offset(x = 80.dp, y = 8.dp).size(48.dp).testTag("entrance-target")
                            .then(if (directFade) Modifier.dalveterEntryFade(activeMode) else Modifier.dikoraEntrance(index = 4))
                            .background(Color.Black).clickable { clicks++ })
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(48)
    }

    private fun samplePixels(): List<Int> {
        val bitmap = bitmap("entrance-canvas")
        try {
            assertEquals(160, bitmap.width)
            assertEquals(96, bitmap.height)
            // Black reference, then opposite ends of the fully expected 48dp target.
            return listOf(24 to 10, 100 to 10, 100 to 53).map { (x, y) ->
                android.graphics.Color.red(bitmap.getPixel(x, y))
            }
        } finally { bitmap.recycle() }
    }

    private fun bitmap(tag: String): Bitmap {
        val frozen = !compose.mainClock.autoAdvance
        val before = compose.mainClock.currentTime
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue("$tag invalid window bounds", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue("$tag clipped or empty bounds", bounds.width > 0f && bounds.height > 0f &&
            abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        // Unlike runOnIdle or captureToImage, runOnUiThread does not wait for a later
        // rendered frame. The animation test alone advances MainTestClock deliberately.
        val cropped = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 360 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue("$tag outside decor or empty crop", box.left >= 0 && box.top >= 0 &&
                box.right <= view.width && box.bottom <= view.height && box.width() > 0 && box.height() > 0)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(box.width() * box.height())
                frame.getPixels(pixels, 0, box.width(), box.left, box.top, box.width(), box.height())
                Bitmap.createBitmap(pixels, box.width(), box.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
        if (frozen) assertEquals("$tag capture advanced the paused animation clock", before, compose.mainClock.currentTime)
        return cropped
    }

    private fun assertPixelsAtExpectedPosition(maxRed: Int) {
        val (reference, top, bottom) = samplePixels()
        assertEquals(0, reference)
        assertTrue("Actual target must be visible at its original top, without stagger/travel", top in 0..maxRed)
        assertTrue("Actual target must fill its original bottom", bottom in 0..maxRed)
    }

    private fun assertClickable() {
        compose.mainClock.autoAdvance = true
        val target = compose.onNodeWithTag("entrance-target")
        target.assertIsDisplayed().assertHasClickAction().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        target.performTouchInput { click(Offset(1f, 1f)) }
        compose.runOnIdle { assertEquals(1, clicks) }
    }
}
