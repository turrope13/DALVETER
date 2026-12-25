package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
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
class DalveterHubHierarchyUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    private val checkbox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
    private fun tile(label: String) = compose.onNode(button and hasText(label) and hasClickAction())
    private val settings = AppearanceSettings(cardShape = AppearanceCardShape.ROUNDED,
        density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)

    @Test fun plannedPrimaryTileIsActuallyFilledAndKeepsEqualPeerGeometryAndRoute() {
        var create = 0
        var planner = 0
        var other = 0
        var primaryColor = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = settings) {
                    val resolved = MaterialTheme.colorScheme.primary.toArgb()
                    SideEffect { primaryColor = resolved }
                    Box(Modifier.size(390.dp, 844.dp)) {
                        OutingHubScreen(ignore, ignore, { planner++ }, { create++ }, ignore, ignore, ignore, ignore)
                    }
                }
            }
        }
        val firstTag = "dalveter-hub-section-0-action-0"
        val secondTag = "dalveter-hub-section-0-action-1"
        val first = compose.onNodeWithTag(firstTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag(secondTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(first.width, second.width, 1f)
        assertEquals(first.height, second.height, 1f)
        assertEquals(first.top, second.top, 1f)
        val primary = bitmap(secondTag)
        val peer = bitmap(firstTag)
        try {
            assertEquals("Actual tile backing must use the theme's filled primary color",
                primaryColor, primary.getPixel(primary.width / 2, primary.height - 5))
            assertTrue("Secondary plan action must not become filled primary",
                peer.getPixel(peer.width / 2, peer.height - 5) != primaryColor)
        } finally { primary.recycle(); peer.recycle() }
        compose.runOnIdle { assertEquals(0, create); assertEquals(0, planner); assertEquals(0, other) }
        tile("Создать план").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, create); assertEquals(0, planner); assertEquals(0, other) }
        tile("Мои планы").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, create); assertEquals(1, planner); assertEquals(0, other) }
    }

    @Test fun normalFavoritesHeaderSharesRowWithEditAndKeepsPinFilterAndRealRoute() {
        var gear = 0
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraAppearanceTheme(darkTheme = false, appearance = settings) {
                    Box(Modifier.size(390.dp, 844.dp)) {
                        ToolsHubScreen(ignore, ignore, ignore, { gear++ }, ignore, ignore, ignore)
                    }
                }
            }
        }
        val edit = compose.onNodeWithTag("dalveter-hub-tools-edit-favorites").assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val filter = compose.onNodeWithTag("dalveter-hub-tools-only-favorites").assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        val heading = compose.onNodeWithText("Избранное", useUnmergedTree = true).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val editBounds = edit.fetchSemanticsNode().boundsInRoot
        assertTrue("Normal heading and edit must share the same vertical band",
            heading.top < editBounds.bottom && editBounds.top < heading.bottom && heading.left < editBounds.left)
        assertTrue(editBounds.bottom <= filter.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Закрепления временные, только для этого экрана").assertIsDisplayed()
        edit.performTouchInput { click(center) }
        val pin = compose.onNode(checkbox and hasText("Закрепить: Снаряжение")).performScrollTo().assertIsDisplayed()
        pin.assertIsOff().performClick().assertIsOn()
        edit.performScrollTo().performClick()
        pin.assertDoesNotExist()
        filter.performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("План безопасности").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, gear); assertEquals(0, other) }
        tile("Снаряжение").performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, gear); assertEquals(0, other) }
    }

    @Test @Config(qualifiers = "w320dp-h760dp-mdpi")
    fun doubleFontFavoritesKeepsOriginalStackedOrderAndEditor() {
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraAppearanceTheme(darkTheme = true, appearance = settings) {
                    Box(Modifier.size(320.dp, 760.dp)) {
                        ToolsHubScreen(ignore, ignore, ignore, ignore, ignore, ignore, ignore)
                    }
                }
            }
        }
        val filter = compose.onNodeWithTag("dalveter-hub-tools-only-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val edit = compose.onNodeWithTag("dalveter-hub-tools-edit-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        filter.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertTrue("Large text retains the original stacked order",
            filter.fetchSemanticsNode().boundsInRoot.bottom <= edit.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Закрепления временные, только для этого экрана").assertExists()
        edit.performScrollTo().performClick()
        compose.onNode(checkbox and hasText("Закрепить: Снаряжение")).performScrollTo().assertIsDisplayed()
        edit.performScrollTo().performClick()
        compose.onNodeWithText("Закрепить: Снаряжение").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, other) }
    }

    @Test fun normalMoreFullWidthRowsAlignIconsAndTextWhilePairsRemainSymmetric() = verifyMore(false)
    @Test @Config(qualifiers = "w320dp-h760dp-mdpi")
    fun doubleFontMoreRetainsVerticalFallbackAndActualRoute() = verifyMore(true)

    private fun verifyMore(large: Boolean) {
        var catalog = 0
        var other = 0
        val ignore: () -> Unit = { other++ }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, if (large) 2f else 1f)) {
                DikoraAppearanceTheme(darkTheme = false, appearance = settings) {
                    Box(Modifier.size(if (large) 320.dp else 390.dp, if (large) 760.dp else 844.dp)) {
                        MoreHubScreen(ignore, ignore, ignore, ignore, ignore, ignore, { catalog++ }, onOpenKnowledge = ignore)
                    }
                }
            }
        }
        val tag = "dalveter-hub-section-0-action-0"
        val action = tile("Все разделы").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val badge = compose.onNodeWithTag("$tag-icon", useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().fetchSemanticsNode().boundsInRoot
        val arrow = compose.onNodeWithTag("$tag-arrow", useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().fetchSemanticsNode().boundsInRoot
        val text = compose.onNodeWithText("Все разделы", useUnmergedTree = true).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals(44f, badge.width, 1f)
        assertEquals(44f, arrow.width, 1f)
        assertEquals(badge.center.y, arrow.center.y, 1f)
        if (large) {
            assertTrue("Double font uses full-width text below the anchors", text.top >= badge.bottom)
        } else {
            assertTrue("Normal row places real title between the anchors", badge.right <= text.left && text.right <= arrow.left)
            assertTrue(text.top < badge.bottom && badge.top < text.bottom)
            val left = compose.onNodeWithTag("dalveter-hub-section-1-action-0").performScrollTo().fetchSemanticsNode().boundsInRoot
            val right = compose.onNodeWithTag("dalveter-hub-section-1-action-1").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(left.width, right.width, 1f)
            assertEquals(left.height, right.height, 1f)
            assertEquals(left.top, right.top, 1f)
            assertTrue(left.right < right.left)
        }
        compose.runOnIdle { assertEquals(0, catalog); assertEquals(0, other) }
        action.performScrollTo().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, catalog); assertEquals(0, other) }
    }

    private fun bitmap(tag: String): Bitmap {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val bounds = node.boundsInWindow
        assertTrue(listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all { it.isFinite() })
        assertTrue(bounds.width > 0f && bounds.height > 0f &&
            abs(bounds.width - node.size.width) <= 1f && abs(bounds.height - node.size.height) <= 1f)
        return compose.runOnUiThread {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height > 0 && view.resources.displayMetrics.densityDpi == 160)
            val origin = IntArray(2)
            view.getLocationInWindow(origin)
            val box = Rect(floor(bounds.left - origin[0]).toInt(), floor(bounds.top - origin[1]).toInt(),
                ceil(bounds.right - origin[0]).toInt(), ceil(bounds.bottom - origin[1]).toInt())
            assertTrue(box.left >= 0 && box.top >= 0 && box.right <= view.width && box.bottom <= view.height &&
                box.width() > 0 && box.height() > 0)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels = IntArray(box.width() * box.height())
                frame.getPixels(pixels, 0, box.width(), box.left, box.top, box.width(), box.height())
                Bitmap.createBitmap(pixels, box.width(), box.height(), Bitmap.Config.ARGB_8888)
            } finally { frame.recycle() }
        }
    }
}
