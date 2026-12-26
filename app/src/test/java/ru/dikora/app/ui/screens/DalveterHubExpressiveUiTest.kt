package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubExpressiveUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private fun tile(label: String) = compose.onNode(button and hasText(label) and hasClickAction())
    private val compactClear = AppearanceSettings(cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT, glassMode = AppearanceGlassMode.CLEAR,
        glassIntensity = 100, motion = AppearanceMotion.OFF)

    @Test fun roundedCompactTilesKeepSymmetryAndGlassChangesOnlyDecorativeBadge() {
        val appearance = mutableStateOf(AppearanceSettings(motion = AppearanceMotion.OFF))
        val clicks = IntArray(3)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = appearance.value) {
                    Box(Modifier.size(390.dp, 844.dp)) {
                        DalveterHubScreen("Подготовка", sections = listOf(DalveterHubSection("Действия", listOf(
                            DalveterHubAction("Карта", "Точки и маршруты", Icons.Rounded.Build) { clicks[0]++ },
                            DalveterHubAction("Погода", "Прогноз и наблюдения", Icons.Rounded.Cloud) { clicks[1]++ },
                            DalveterHubAction("Снаряжение", "Комплекты и список вещей", Icons.Rounded.Build) { clicks[2]++ },
                        ))))
                    }
                }
            }
        }
        fun bounds(index: Int) = compose.onNodeWithTag("dalveter-hub-section-0-action-$index")
            .assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).fetchSemanticsNode().boundsInRoot
        fun pairedGeometry(): Float {
            val first = bounds(0)
            val second = bounds(1)
            assertEquals(first.width, second.width, 1f)
            assertEquals(first.height, second.height, 1f)
            assertEquals(first.top, second.top, 1f)
            assertTrue(first.right < second.left)
            assertTrue(bounds(2).width > first.width * 1.9f)
            for (index in 0..1) {
                val prefix = "dalveter-hub-section-0-action-$index"
                val icon = compose.onNodeWithTag("$prefix-icon", useUnmergedTree = true)
                    .assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode().boundsInRoot
                val arrow = compose.onNodeWithTag("$prefix-arrow", useUnmergedTree = true)
                    .assertIsDisplayed().assertHasNoClickAction().fetchSemanticsNode().boundsInRoot
                assertEquals(44f, icon.width, 1f)
                assertEquals(44f, icon.height, 1f)
                assertEquals(icon.width, arrow.width, 1f)
                assertEquals(icon.height, arrow.height, 1f)
                assertEquals(icon.center.y, arrow.center.y, 1f)
            }
            return first.height
        }
        val comfortableHeight = pairedGeometry()
        compose.runOnIdle { appearance.value = compactClear.copy(glassMode = AppearanceGlassMode.OFF) }
        val compactHeight = pairedGeometry()
        assertTrue("Compact spacing must actually reduce card height", compactHeight <= comfortableHeight - 4f)
        val badgeTag = "dalveter-hub-section-0-action-0-icon"
        val flat = bitmap(badgeTag)
        compose.runOnIdle { appearance.value = compactClear }
        assertEquals(compactHeight, pairedGeometry(), 1f)
        assertFalse("Glass setting must repaint the real badge", flat.sameAs(bitmap(badgeTag)))
        compose.runOnIdle { assertTrue(clicks.all { it == 0 }) }
        tile("Карта").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(listOf(1, 0, 0), clicks.toList()) }
    }

    @Test fun outingFrostKeepsFullSegmentNamesAndActualPlannedRoute() {
        var planner = 0
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = false, appearance = AppearanceSettings(
                    glassMode = AppearanceGlassMode.FROST, glassIntensity = 100, motion = AppearanceMotion.OFF)) {
                    Box(Modifier.size(390.dp, 844.dp)) {
                        OutingHubScreen(ignore, ignore, { planner++ }, ignore, ignore, ignore, ignore, ignore)
                    }
                }
            }
        }
        val planned = compose.onNodeWithTag("dalveter-outing-segment-planned").assertIsSelected()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertExactRenderedText("Запланированные", requireSingleLine = true)
        planned.assertIsDisplayed()
        tile("Мои планы").performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, planner); assertEquals(0, other) }
        compose.onNodeWithTag("dalveter-outing-segment-active").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Мои планы").assertDoesNotExist()
        tile("Начать выезд").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, planner); assertEquals(0, other) }
    }

    @Test @Config(qualifiers = "w320dp-h760dp-mdpi")
    fun compactToolsAtDoubleFontKeepSearchAndOneRealAction() {
        var gear = 0
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = compactClear) {
                    Box(Modifier.size(320.dp, 760.dp)) {
                        ToolsHubScreen(ignore, ignore, ignore, { gear++ }, ignore, ignore, ignore)
                    }
                }
            }
        }
        assertExactRenderedText("Инструменты", requireSingleLine = true)
        compose.onNodeWithTag("dalveter-hub-tools-search").performScrollTo().performTextInput("снаряжение")
        val action = tile("Снаряжение").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        assertExactRenderedText("Снаряжение")
        compose.onNodeWithText("План безопасности").assertDoesNotExist()
        action.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, gear); assertEquals(0, other) }
        compose.onNodeWithTag("dalveter-hub-tools-clear-search").performScrollTo().performClick()
        compose.onNodeWithText("План безопасности").performScrollTo().assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w320dp-h760dp-mdpi")
    fun compactMoreAtDoubleFontKeepsActualBackupDestination() {
        var backup = 0
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraAppearanceTheme(darkTheme = false, appearance = compactClear) {
                    Box(Modifier.size(320.dp, 760.dp)) {
                        MoreHubScreen(ignore, ignore, ignore, ignore, ignore, { backup++ }, ignore)
                    }
                }
            }
        }
        assertExactRenderedText("Ещё", requireSingleLine = true)
        compose.onNodeWithTag("dalveter-hub-more-search").performScrollTo().performTextInput("резервное")
        val action = tile("Резервное копирование").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        assertExactRenderedText("Резервное копирование")
        assertExactRenderedText("Создание и проверка архивов")
        compose.onNodeWithText("Личный профиль").assertDoesNotExist()
        action.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, backup); assertEquals(0, other) }
    }

    /** Attached-window NATIVE View pixels from the same accepted capture path as navigation.
     * Preserve the complete real 44dp badge crop; never use token proxies or image resizing. */
    private fun bitmap(tag: String): Bitmap {
        val frozen = !compose.mainClock.autoAdvance
        val before = compose.mainClock.currentTime
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue("$tag invalid window bounds", listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue("$tag clipped or empty bounds", bounds.width > 0f && bounds.height > 0f &&
            abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        val cropped = compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue("$tag outside decor or wrong badge crop", box.left >= 0 && box.top >= 0 &&
                box.right <= view.width && box.bottom <= view.height && box.width() == 44 && box.height() == 44)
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

    private fun assertExactRenderedText(text: String, requireSingleLine: Boolean = false) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue(it(layouts))
        }
        val layout = layouts.single()
        assertEquals(text, layout.layoutInput.text.text)
        val lastLine = layout.lineCount - 1
        val diagnostic = "DV_HUB_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${layout.multiParagraph.width} paragraphHeightPx=${layout.multiParagraph.height} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=${layout.lineCount} lastEnd=${if (lastLine >= 0) layout.getLineEnd(lastLine, visibleEnd = true) else -1} " +
            "expectedEnd=${text.length} ellipsized=${lastLine >= 0 && layout.isLineEllipsized(lastLine)} " +
            "leftPx=${if (lastLine >= 0) layout.getLineLeft(lastLine) else -1f} " +
            "rightPx=${if (lastLine >= 0) layout.getLineRight(lastLine) else -1f} " +
            "bottomPx=${if (lastLine >= 0) layout.getLineBottom(lastLine) else -1f}"
        assertFalse(diagnostic, layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any(layout::isLineEllipsized))
        if (requireSingleLine) assertEquals("Headline/segment must fit on one line: $text", 1, layout.lineCount)
        assertEquals("Full text must remain rendered", text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
    }
}
