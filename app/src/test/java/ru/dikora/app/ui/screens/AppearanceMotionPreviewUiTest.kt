package ru.dikora.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Actual preview marker drawn under a paused native test clock; no app data or screenshots saved. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceMotionPreviewUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val resolver get() = context.contentResolver
    private val prefs get() = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private var oldScale: String? = null
    private var oldAppearancePresent = false
    private var oldAppearanceRaw: String? = null
    private val motion = mutableStateOf(AppearanceMotion.SYSTEM)
    private val canvasTag = "appearance-motion-canvas"
    private val markerTag = "appearance-motion-marker"
    private val playTag = "appearance-motion-play"

    @Before fun rememberRawState() {
        oldScale = Settings.Global.getString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE)
        oldAppearancePresent = prefs.contains(AppearancePreferences.DOCUMENT_KEY)
        oldAppearanceRaw = prefs.getString(AppearancePreferences.DOCUMENT_KEY, null)
    }

    @After fun restoreRawScaleAndProveNoAppearanceWrite() {
        compose.mainClock.autoAdvance = true
        Settings.Global.putString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, oldScale)
        assertEquals(oldScale, Settings.Global.getString(resolver, Settings.Global.ANIMATOR_DURATION_SCALE))
        assertEquals(oldAppearancePresent, prefs.contains(AppearancePreferences.DOCUMENT_KEY))
        assertEquals(oldAppearanceRaw, prefs.getString(AppearancePreferences.DOCUMENT_KEY, null))
    }

    @Test fun systemReplayUsesOnlyFiniteShallowFadeAndModeChangeCancelsWithoutReplay() {
        render(AppearanceMotion.SYSTEM, 1f)
        val geometry = markerGeometry()
        assertSettled(geometry)
        frames(4) // no automatic entrance or palette/mode replay on initial composition
        assertSettled(geometry)
        verifyEarlyReplay(maxRed = 16, witnessMinimum = 9, geometry = geometry)
        // Replay before the nominal 220ms animation has finished. The second local
        // preview must start explicitly again and not create another visible target.
        verifyEarlyReplay(maxRed = 16, witnessMinimum = 9, geometry = geometry)
        frames(18) // 288ms after the explicit replay, beyond 220ms + frame allowance
        assertSettled(geometry)
        verifyEarlyReplay(maxRed = 16, witnessMinimum = 9, geometry = geometry)
        compose.runOnUiThread { motion.value = AppearanceMotion.REDUCED }
        frames(2)
        assertSettled(geometry)
        frames(18)
        assertSettled(geometry)
        // Changing to the permitted reduced mode did not replay by itself; only this click does.
        verifyEarlyReplay(maxRed = 9, witnessMinimum = 1, geometry = geometry)
        frames(12)
        assertSettled(geometry)
    }

    @Test fun reducedReplayUsesSmallerFiniteFadeThenSettles() {
        render(AppearanceMotion.REDUCED, 1f)
        val geometry = markerGeometry()
        assertSettled(geometry)
        verifyEarlyReplay(maxRed = 9, witnessMinimum = 1, geometry = geometry)
        frames(10) // 160ms after early frames; >120ms plus allowance
        assertSettled(geometry)
    }

    @Test fun offPreviewNeverFadesEvenAtSystemScaleOne() = verifySnap(AppearanceMotion.OFF, 1f)
    @Test fun systemPreviewNeverFadesWhenSystemScaleZero() = verifySnap(AppearanceMotion.SYSTEM, 0f)
    @Test fun reducedPreviewNeverFadesWhenSystemScaleZero() = verifySnap(AppearanceMotion.REDUCED, 0f)

    @Test fun actualAppearanceDraftPreviewIsReachableAndNeverSavesOrOpensConfirmation() {
        assertTrue(Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
        val submissions = mutableListOf<AppearanceSettings>()
        var exits = 0
        val confirmed = AppearanceSettings()
        compose.setContent {
            DikoraAppearanceTheme(false, confirmed) {
                AppearanceScreen(current = confirmed, previewScheme = ::resolveDalveterAppearanceScheme,
                    onApply = { submissions += it }, onBack = { exits++ })
            }
        }
        val reduced = compose.onNodeWithTag("appearance-motion-REDUCED")
        reduced.performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
        reduced.assertIsSelected()
        val preview = compose.onNodeWithTag(playTag).performScrollTo()
        assertAccessiblePlay()
        preview.performTouchInput { click(center) }
        compose.waitForIdle()
        reduced.assertIsSelected()
        compose.onNodeWithTag(markerTag, useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithText("Применить оформление?").assertDoesNotExist()
        compose.onNodeWithTag("appearance-apply").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.runOnIdle {
            assertTrue(submissions.isEmpty())
            assertEquals(0, exits)
        }
    }

    private fun render(mode: AppearanceMotion, scale: Float) {
        assertTrue(Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale))
        assertEquals(scale, Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, -1f), 0f)
        motion.value = mode
        var width = 0
        var font = 0f
        compose.setContent {
            val config = LocalConfiguration.current
            val density = LocalDensity.current
            SideEffect { width = config.screenWidthDp; font = density.fontScale }
            DikoraAppearanceTheme(false, AppearanceSettings()) {
                // Known high-contrast pigments make 3% and 6% real opacity differences
                // observable. All sample geometry/animation still uses the production component.
                MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
                    primary = Color.Black, surfaceContainerHigh = Color.White)) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        AppearanceMotionPreview(motion.value, enabled = true)
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(320, width); assertEquals(2f, font, 0f) }
        assertAccessiblePlay()
        compose.mainClock.autoAdvance = false
    }

    private fun assertAccessiblePlay() {
        val play = compose.onNodeWithTag(playTag).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val node = play.fetchSemanticsNode()
        assertTrue(with(node.layoutInfo.density) { node.touchBoundsInRoot.width.toDp() } >= 48.dp)
        assertTrue(with(node.layoutInfo.density) { node.touchBoundsInRoot.height.toDp() } >= 48.dp)
        val label = compose.onNode(hasText("Показать анимацию") and hasAnyAncestor(hasTestTag(playTag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals("Показать анимацию", layout.layoutInput.text.text)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertFalse(layout.didOverflowHeight || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(layout.layoutInput.text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private fun verifySnap(mode: AppearanceMotion, scale: Float) {
        render(mode, scale)
        val geometry = markerGeometry()
        assertSettled(geometry)
        compose.onNodeWithTag(playTag).performClick()
        repeat(5) { frames(1); assertSettled(geometry) }
        frames(18)
        assertSettled(geometry)
    }

    private fun verifyEarlyReplay(maxRed: Int, witnessMinimum: Int, geometry: androidx.compose.ui.geometry.Rect) {
        val before = compose.mainClock.currentTime
        compose.onNodeWithTag(playTag).performClick()
        val reds = List(3) { frames(1); sampleRed(geometry) }
        assertTrue(compose.mainClock.currentTime - before in 1L..64L)
        assertTrue("Early rendered alpha outside shallow fade: $reds", reds.all { it in 0..maxRed })
        assertTrue("Explicit replay must visibly fade within early frames: $reds", reds.any { it in witnessMinimum..maxRed })
    }

    private fun frames(count: Int) { repeat(count) { compose.mainClock.advanceTimeByFrame() } }

    private fun markerGeometry(): androidx.compose.ui.geometry.Rect {
        val marker = compose.onNodeWithTag(markerTag, useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().assertWidthIsEqualTo(72.dp).assertHeightIsEqualTo(32.dp)
        compose.onAllNodesWithTag(markerTag, useUnmergedTree = true).assertCountEquals(1)
        return marker.fetchSemanticsNode().boundsInWindow
    }

    private fun assertSettled(geometry: androidx.compose.ui.geometry.Rect) = assertEquals(0, sampleRed(geometry))

    private fun sampleRed(geometry: androidx.compose.ui.geometry.Rect): Int {
        assertEquals(geometry, markerGeometry())
        val before = compose.mainClock.currentTime
        val node = compose.onNodeWithTag(canvasTag, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
            .assertHeightIsEqualTo(64.dp).fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(bounds.width > 0f && bounds.height > 0f && abs(bounds.width - node.size.width) <= 1f &&
            abs(bounds.height - node.size.height) <= 1f)
        val result = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 320 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue(box.left >= 0 && box.top >= 0 && box.right <= view.width && box.bottom <= view.height &&
                box.width() >= 80 && box.height() == 64)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val center = bitmap.getPixel(box.centerX(), box.centerY())
                val background = bitmap.getPixel(box.left + 4, box.centerY())
                assertEquals(android.graphics.Color.WHITE, background)
                assertEquals(255, android.graphics.Color.alpha(center))
                assertEquals(android.graphics.Color.red(center), android.graphics.Color.green(center))
                assertEquals(android.graphics.Color.red(center), android.graphics.Color.blue(center))
                android.graphics.Color.red(center)
            } finally { bitmap.recycle() }
        }
        assertEquals("Native capture must not advance paused animation clock", before, compose.mainClock.currentTime)
        return result
    }
}
