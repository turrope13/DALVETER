package ru.dikora.app.ui

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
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
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Profile presentation only. Every destination is an isolated callback or existing local dialog. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileExpressiveRowsUiTest {
    @get:Rule val compose = createComposeRule()

    private val rows = listOf(
        "account", "appearance", "data-access", "control", "offline", "backup", "licenses"
    )
    private val appearanceSubtitle = "Цвета, стекло, формы, значки, плотность и анимации"

    @Test fun normalProfileHasEqualRowsAndRoundDecorativeBadgesWithGlass() {
        val opened = render(390, 1f, AppearanceGlassMode.FROST, AppearanceIconStyle.ROUNDED)
        compose.onNodeWithTag("profile-hero").performScrollTo().assertWidthIsEqualTo(358.dp)
        compose.onNodeWithTag("profile-hero-badge", useUnmergedTree = true)
            .assertIsDisplayed().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            .assert(hasClickAction().not())
        val anchors = mutableListOf<Float>()
        for (key in rows) {
            val row = row(key).performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(358.dp)
                .assertHeightIsAtLeast(48.dp).assertHasClickAction()
            val badge = compose.onNodeWithTag("profile-row-badge-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
            val chevron = compose.onNodeWithTag("profile-row-chevron-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
            badge.assert(hasClickAction().not())
            chevron.assert(hasClickAction().not())
            assertEquals(badge.fetchSemanticsNode().boundsInRoot.center.y,
                chevron.fetchSemanticsNode().boundsInRoot.center.y, 1f)
            anchors += row.fetchSemanticsNode().boundsInRoot.left
        }
        assertTrue("Equal row gutter", anchors.all { kotlin.math.abs(it - anchors.first()) <= 1f })
        assertCompleteSettingsSubtitle(1f)
        clickRoutes()
        compose.runOnIdle { assertEquals(listOf("account", "appearance", "control", "offline", "backup"), opened) }
        row("data-access").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithText("На устройстве").assertExists()
        compose.onNodeWithText("Закрыть").assertIsDisplayed().performTouchInput { click(center) }
        compose.onNodeWithText("На устройстве").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun compactProfileRetainsWholeSettingsSubtitleAndLargeTargetsWithoutDecorations() {
        val opened = render(320, 2f, AppearanceGlassMode.CLEAR, AppearanceIconStyle.OUTLINE)
        compose.onNodeWithTag("profile-hero").performScrollTo().assertWidthIsEqualTo(288.dp)
        compose.onNodeWithTag("profile-hero-badge", useUnmergedTree = true).assertDoesNotExist()
        for (key in rows) {
            row(key).performScrollTo().assertIsDisplayed().assertWidthIsEqualTo(288.dp)
                .assertHeightIsAtLeast(80.dp).assertHasClickAction()
            compose.onNodeWithTag("profile-row-badge-$key", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithTag("profile-row-chevron-$key", useUnmergedTree = true).assertDoesNotExist()
        }
        assertCompleteSettingsSubtitle(2f)
        compose.onNodeWithTag("profile-theme-toggle").performScrollTo().assertIsOff()
            .assertHeightIsAtLeast(80.dp).performTouchInput { click(center) }
        compose.onNodeWithTag("profile-theme-toggle").assertIsOn()
        clickRoutes()
        compose.runOnIdle { assertEquals(listOf("theme", "account", "appearance", "control", "offline", "backup"), opened) }
    }

    private fun render(width: Int, font: Float, glass: AppearanceGlassMode, icons: AppearanceIconStyle): MutableList<String> {
        val opened = mutableListOf<String>()
        val settings = AppearanceSettings(iconStyle = icons, glassMode = glass, glassIntensity = 100,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT)
        var androidWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        compose.setContent {
            var dark by remember { mutableStateOf(false) }
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                androidWidth = configuration.screenWidthDp
                androidFont = configuration.fontScale
                composeDensity = density.density
                composeFont = density.fontScale
            }
            DikoraAppearanceTheme(darkTheme = dark, appearance = settings) {
                ProfileScreen(
                    darkTheme = dark,
                    onDarkThemeChange = { dark = it; opened.add("theme") },
                    onOpenCommunity = { opened.add("account") },
                    onOpenControlCenter = { opened.add("control") },
                    onOpenOfflineCenter = { opened.add("offline") },
                    onOpenBackupCenter = { opened.add("backup") },
                    onOpenAppearance = { opened.add("appearance") }
                )
            }
        }
        compose.runOnIdle {
            assertEquals(width, androidWidth)
            assertEquals(font, androidFont, 0f)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(font, composeFont, 0f)
        }
        return opened
    }

    private fun row(key: String) = compose.onNodeWithTag("profile-row-$key")

    private fun clickRoutes() {
        listOf("account", "appearance", "control", "offline", "backup").forEach { key ->
            row(key).performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        }
    }

    private fun assertCompleteSettingsSubtitle(font: Float) {
        val label = compose.onNode(hasText(appearanceSubtitle) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(appearanceSubtitle, layout.layoutInput.text.text)
        assertEquals(font, layout.layoutInput.density.fontScale, 0f)
        assertTrue(layout.lineCount > 0)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth ||
            (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(appearanceSubtitle.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        val node = label.fetchSemanticsNode()
        assertEquals(node.size.width.toFloat(), node.boundsInRoot.width, 1f)
        assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, 1f)
    }
}
