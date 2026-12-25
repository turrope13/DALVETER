package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
import ru.dikora.app.AppTab
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraBottomNavigation
import ru.dikora.app.ui.theme.DikoraForwardChevron
import ru.dikora.app.ui.theme.DalveterGlassDepth
import ru.dikora.app.ui.theme.DalveterGlassFinish
import ru.dikora.app.ui.theme.dalveterGlassChromeTokens
import ru.dikora.app.ui.theme.dalveterNavigationChromeForeground
import ru.dikora.app.ui.theme.appearanceColorScheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPremiumNavigationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
    private val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private fun tab(label: String) = compose.onNode(role and (hasText(label) or hasContentDescription(label)))
    private var originalScale: String? = null

    @Before fun rememberScale() {
        originalScale = Settings.Global.getString(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE)
        assertTrue(Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
    }
    @After fun restoreScale() {
        compose.mainClock.autoAdvance = true
        assertTrue(Settings.Global.putString(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, originalScale))
    }

    @Test fun pearlWidePillUsesInterruptibleMotionAndKeepsFiveEqualTargets() {
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        val appearance = AppearanceSettings(basePalette = AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.FROST,
            glassIntensity = 80, motion = AppearanceMotion.SYSTEM)
        var actualWidth = 0
        var androidFont = 0f
        var density = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val metrics = LocalDensity.current
            SideEffect { actualWidth = configuration.screenWidthDp; androidFont = configuration.fontScale
                density = metrics.density; composeFont = metrics.fontScale }
            DikoraAppearanceTheme(darkTheme = false, appearance = appearance) {
                Box(Modifier.width(390.dp)) {
                    DikoraBottomNavigation(selected.value, { clicks += it; selected.value = it })
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(390, actualWidth); assertEquals(1f, androidFont, 0f)
            assertEquals(1f, density, 0f); assertEquals(1f, composeFont, 0f)
        }
        compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
        val before = labels.map { tab(it).assertIsDisplayed().assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp).fetchSemanticsNode().boundsInRoot }
        assertTrue(before.maxOf { it.width } - before.minOf { it.width } <= 1f)
        compose.onNodeWithTag("dv_nav_icon_0", useUnmergedTree = true)
            .assertWidthIsEqualTo(52.dp).assertHeightIsEqualTo(28.dp)
        compose.mainClock.autoAdvance = false
        val initialSettled = samplePill(0)
        tab("Инструменты").performClick()
        compose.mainClock.advanceTimeByFrame()
        tab("Инструменты").assertIsSelected()
        val earlyTools = samplePill(3)
        assertTrue("Old target has not reached settled tint", colorDistance(earlyTools, initialSettled) >= 3)
        // Retarget while the first decorative spring is still underway, not after it has settled.
        tab("Ещё").performClick()
        compose.mainClock.advanceTimeByFrame()
        tab("Ещё").assertIsSelected()
        tab("Инструменты").assertIsNotSelected()
        val earlyMore = samplePill(4)
        compose.mainClock.advanceTimeBy(800)
        val settledMore = samplePill(4)
        assertTrue("New selection animates after interruption", colorDistance(earlyMore, settledMore) >= 3)
        assertEquals(before, labels.map { tab(it).fetchSemanticsNode().boundsInRoot })
        compose.mainClock.autoAdvance = true
        compose.runOnIdle { assertEquals(listOf(AppTab.TOOLS, AppTab.MORE), clicks) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h760dp-mdpi", fontScale = 2f)
    fun natureCompactDockSnapsAndKeepsEveryAccessibleTab() {
        val selected = mutableStateOf(AppTab.HOME)
        val clicks = mutableListOf<AppTab>()
        var actualWidth = 0
        var androidFont = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalConfiguration.current
            val metrics = LocalDensity.current
            SideEffect { actualWidth = configuration.screenWidthDp; androidFont = configuration.fontScale; composeFont = metrics.fontScale }
            DikoraAppearanceTheme(darkTheme = true,
                appearance = AppearanceSettings(basePalette = AppearanceBasePalette.NATURE, motion = AppearanceMotion.OFF)) {
                Box(Modifier.width(320.dp)) { DikoraBottomNavigation(selected.value, { clicks += it; selected.value = it }) }
            }
        }
        compose.runOnIdle {
            assertEquals(320, actualWidth); assertEquals(2f, androidFont, 0f); assertEquals(2f, composeFont, 0f)
        }
        compose.onAllNodes(role and hasClickAction()).assertCountEquals(5)
        labels.forEach { label -> tab(label).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp) }
        compose.onNodeWithTag("dv_nav_icon_0", useUnmergedTree = true).assertWidthIsEqualTo(40.dp)
        tab("Ещё").performTouchInput { click(center) }
        compose.waitForIdle()
        tab("Ещё").assertIsSelected(); tab("Главная").assertIsNotSelected()
        compose.runOnIdle { assertEquals(listOf(AppTab.MORE), clicks) }
    }

    @Test fun premiumChevronRemainsDecorativeAndDoesNotCreateSecondAction() {
        var clicks = 0
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = false,
                appearance = AppearanceSettings(basePalette = AppearanceBasePalette.PEARL, glassMode = AppearanceGlassMode.CLEAR)) {
                Box(Modifier.size(80.dp).testTag("premium-parent").clickable { clicks++ }, contentAlignment = Alignment.Center) {
                    DikoraForwardChevron(modifier = Modifier.testTag("premium-chevron"), tint = MaterialTheme.colorScheme.primary,
                        backdropColor = MaterialTheme.colorScheme.surface)
                }
            }
        }
        compose.onNodeWithTag("premium-chevron", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp).assertHasNoClickAction()
        compose.onNodeWithTag("premium-parent").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun premiumDockAndIndicatorInkContrastAcrossThemesAndAccents() {
        val bases = AppearanceBasePalette.entries.filter { it != AppearanceBasePalette.NEUTRAL && it != AppearanceBasePalette.VIOLET }
        assertTrue(bases.size >= 5)
        for (base in bases) for (dark in listOf(false, true)) for (accent in listOf(null, "#D14D1F", "#2D65C4", "#16AF95", "#FFFFFF", "#000000")) {
            val appearance = AppearanceSettings(basePalette = base, navigationAccentHex = accent)
            val actual = resolveDalveterAppearanceScheme(appearance, dark)
            val colors = appearanceColorScheme(actual, accent, dark = actual.background.luminance() < 0.5f)
            for (finish in DalveterGlassFinish.entries) for (intensity in listOf(0, 50, 100)) {
                val tokens = dalveterGlassChromeTokens(colors.surface, dalveterNavigationChromeForeground(colors, premium = true), colors.outlineVariant,
                    depth = DalveterGlassDepth.PANEL, backdrop = actual.background,
                    glassMode = finish, intensity = intensity)
                for (surface in listOf(tokens.top, tokens.center, tokens.bottom)) {
                    assertTrue("Active label contrast", contrast(colors.primary, surface) >= 4.5f)
                    assertTrue("Inactive label contrast", contrast(colors.onSurfaceVariant, surface) >= 4.5f)
                    for (alpha in listOf(0.62f, 1f)) {
                        val pill = colors.primaryContainer.copy(alpha = alpha).compositeOver(surface)
                        assertTrue("Active decorative icon contrast", contrast(colors.onPrimaryContainer, pill) >= 3f)
                    }
                }
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    private fun samplePill(index: Int): Int {
        val frozen = !compose.mainClock.autoAdvance
        val before = compose.mainClock.currentTime
        val node = compose.onNodeWithTag("dv_nav_icon_$index", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        val pixel = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height > 0 &&
                view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val rect = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue(rect.left >= 0 && rect.top >= 0 && rect.right <= view.width && rect.bottom <= view.height)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame)); frame.getPixel(rect.left + rect.width()/8, rect.top + rect.height()/2)
            } finally { frame.recycle() }
        }
        if (frozen) assertEquals("Native crop must not advance paused animation clock", before, compose.mainClock.currentTime)
        return pixel
    }

    private fun colorDistance(a: Int, b: Int): Int =
        abs(android.graphics.Color.red(a)-android.graphics.Color.red(b)) +
        abs(android.graphics.Color.green(a)-android.graphics.Color.green(b)) +
        abs(android.graphics.Color.blue(a)-android.graphics.Color.blue(b))
}
