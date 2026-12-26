package ru.dikora.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/** Actual Profile screen on opt-in premium palettes. No repository or private data. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfilePremiumVisualUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val rows = listOf("account", "appearance", "data-access", "control", "offline", "backup", "licenses")
    private val routes = listOf("account", "appearance", "control", "offline", "backup")
    private val opened = mutableListOf<String>()
    private var outline = 0
    private var onSurface = 0
    private var onVariant = 0

    @Test fun pearlProfileUsesSoftRowsAndLargerDecorativeAnchorsWithoutChangingRoutes() {
        open(390, 1f, darkInitially = false, palette = AppearanceBasePalette.PEARL)
        assertInitialViewport(390, 1f)
        compose.onNodeWithTag("profile-hero-badge", useUnmergedTree = true).assertIsDisplayed()
            .assertWidthIsEqualTo(52.dp).assertHeightIsEqualTo(52.dp).assertHasNoClickAction()
        for (key in rows) {
            val row = row(key).performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(358.dp)
                .assertHeightIsAtLeast(48.dp).assertHasClickAction()
            val badge = compose.onNodeWithTag("profile-row-badge-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).assertHasNoClickAction()
            val arrow = compose.onNodeWithTag("profile-row-chevron-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp).assertHasNoClickAction()
            assertEquals(badge.fetchSemanticsNode().boundsInRoot.center.y, arrow.fetchSemanticsNode().boundsInRoot.center.y, 1f)
            if (key == "account") {
                val bitmap = capture(row, 390)
                try {
                    val middle = bitmap.height / 2
                    val rim = bitmap.getPixel(0, middle)
                    val inside = bitmap.getPixel(4, middle)
                    assertEquals(255, android.graphics.Color.alpha(inside))
                    assertTrue("Actual rim is softer than the original opaque outline",
                        distance(rim, inside) * 2 < distance(outline, inside) + 2)
                    assertTrue(contrast(onSurface, inside) >= 4.5 && contrast(onVariant, inside) >= 4.5)
                } finally { bitmap.recycle() }
            }
        }
        checkRoutes()
        compose.runOnIdle { assertEquals(routes, opened) }
        row("data-access").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithText("На устройстве").assertExists()
        compose.onNodeWithText("Закрыть").assertIsDisplayed().performTouchInput { click(center) }
        compose.onNodeWithText("На устройстве").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun naturalPremiumProfileKeepsFullTextAndReachableControlsAtDoubleFont() {
        open(320, 2f, darkInitially = true, palette = AppearanceBasePalette.NATURE)
        assertInitialViewport(320, 2f)
        compose.onNodeWithTag("profile-hero-badge", useUnmergedTree = true).assertDoesNotExist()
        for (key in rows) {
            val action = row(key).performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(288.dp)
                .assertHeightIsAtLeast(80.dp).assertHasClickAction()
            val node = action.fetchSemanticsNode()
            assertTrue(with(node.layoutInfo.density) { node.touchBoundsInRoot.height.toDp() } >= 48.dp)
            compose.onNodeWithTag("profile-row-badge-$key", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithTag("profile-row-chevron-$key", useUnmergedTree = true).assertDoesNotExist()
        }
        val subtitle = "Цвета, стекло, формы, значки, плотность и анимации"
        compose.onNodeWithText(subtitle, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        assertComplete(subtitle, 2f)
        compose.onNodeWithTag("profile-theme-toggle").performScrollTo().assertIsOn().assertHeightIsAtLeast(80.dp)
            .performTouchInput { click(center) }
        compose.onNodeWithTag("profile-theme-toggle").assertIsOff()
        checkRoutes()
        compose.runOnIdle { assertEquals(listOf("theme") + routes, opened) }
    }

    private fun open(width: Int, font: Float, darkInitially: Boolean, palette: AppearanceBasePalette) {
        val appearance = AppearanceSettings(basePalette = palette, iconStyle = AppearanceIconStyle.ROUNDED,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT,
            glassMode = AppearanceGlassMode.FROST, glassIntensity = 75, motion = AppearanceMotion.OFF)
        var actualWidth = 0
        var actualFont = 0f
        compose.setContent {
            var dark by remember { mutableStateOf(darkInitially) }
            val config = LocalConfiguration.current
            val density = LocalDensity.current
            DikoraAppearanceTheme(dark, appearance) {
                val colors = MaterialTheme.colorScheme
                SideEffect {
                    actualWidth = config.screenWidthDp; actualFont = density.fontScale
                    outline = colors.outline.toArgb(); onSurface = colors.onSurface.toArgb()
                    onVariant = colors.onSurfaceVariant.toArgb()
                }
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    ProfileScreen(darkTheme = dark, onDarkThemeChange = { dark = it; opened += "theme" },
                        onOpenCommunity = { opened += "account" }, onOpenControlCenter = { opened += "control" },
                        onOpenOfflineCenter = { opened += "offline" }, onOpenBackupCenter = { opened += "backup" },
                        onOpenAppearance = { opened += "appearance" })
                }
            }
        }
        compose.runOnIdle { assertEquals(width, actualWidth); assertEquals(font, actualFont, 0f) }
    }

    private fun assertInitialViewport(width: Int, font: Float) {
        val hero = compose.onNodeWithTag("profile-hero").assertIsDisplayed().assertWidthIsEqualTo((width - 32).dp)
        val account = row("account").assertIsDisplayed().assertWidthIsEqualTo((width - 32).dp)
        val a = hero.getBoundsInRoot(); val b = account.getBoundsInRoot()
        assertEquals(16f, a.left.value, 1f); assertEquals(a.left.value, b.left.value, 1f)
        assertEquals(a.right.value, b.right.value, 1f); assertTrue(a.top >= 8.dp && b.top > a.bottom)
        for (panel in listOf(hero, account)) {
            val actual = panel.getBoundsInRoot(); val full = panel.getUnclippedBoundsInRoot()
            assertEquals((full.bottom-full.top).value, (actual.bottom-actual.top).value, 1f)
        }
        for (text in listOf("Профиль", "Личные данные, настройки и резервные копии", "Мой профиль", "Имя, фото, интересы и видимость"))
            assertComplete(text, font)
    }

    private fun assertComplete(text: String, font: Float) {
        val node = compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text); assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse("Complete Profile label required: $text", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }

    private fun row(key: String) = compose.onNodeWithTag("profile-row-$key")
    private fun checkRoutes() { routes.forEach { row(it).performScrollTo().assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) } } }

    private fun capture(action: SemanticsNodeInteraction, width: Int): Bitmap {
        val node = action.fetchSemanticsNode(); val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(abs(bounds.width-node.size.width)<=1f && abs(bounds.height-node.size.height)<=1f)
        return compose.runOnUiThread {
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width==width && view.height>0 && view.resources.displayMetrics.densityDpi==160)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val box=Rect(floor(bounds.left-origin[0]).toInt(),floor(bounds.top-origin[1]).toInt(),
                ceil(bounds.right-origin[0]).toInt(),ceil(bounds.bottom-origin[1]).toInt())
            assertTrue(box.left>=0 && box.top>=0 && box.right<=view.width && box.bottom<=view.height && box.width()>=48 && box.height()>=48)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val pixels=IntArray(box.width()*box.height())
                frame.getPixels(pixels,0,box.width(),box.left,box.top,box.width(),box.height())
                Bitmap.createBitmap(pixels,box.width(),box.height(),Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
    }

    private fun distance(a:Int,b:Int)=abs(android.graphics.Color.red(a)-android.graphics.Color.red(b)) +
        abs(android.graphics.Color.green(a)-android.graphics.Color.green(b)) + abs(android.graphics.Color.blue(a)-android.graphics.Color.blue(b))
    private fun luminance(c:Int):Double {
        fun linear(i:Int):Double { val v=i/255.0; return if(v<=0.04045) v/12.92 else ((v+0.055)/1.055).pow(2.4) }
        return 0.2126*linear(android.graphics.Color.red(c))+0.7152*linear(android.graphics.Color.green(c))+0.0722*linear(android.graphics.Color.blue(c))
    }
    private fun contrast(a:Int,b:Int):Double { val x=luminance(a);val y=luminance(b);return (maxOf(x,y)+0.05)/(minOf(x,y)+0.05) }
}
