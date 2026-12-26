package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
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
import ru.dikora.app.ui.screens.AiPrivacyStatusCard
import ru.dikora.app.ui.theme.DikoraTheme

/** Presentation-only fixtures: no repository, provider, or privacy mutation. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiPrivacyStatusCardUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun normalWidthShowsFullDisabledStatusAndIndependentActions() {
        verify(390, 1f, "Личные данные выключены · доступен справочник", "Авто (Core 3.0)")
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun compactLargeTextShowsFullDisabledStatusAndIndependentActions() {
        verify(320, 2f, "Личные данные выключены · доступен справочник", "Авто (Core 3.0)")
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun compactLargeTextShowsAllEnabledModulesAndIndependentActions() {
        verify(
            320, 2f,
            "Личные данные включены: JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, COMMUNITY",
            "На телефоне"
        )
    }

    private fun verify(width: Int, font: Float, status: String, provider: String) {
        val actions = mutableListOf<String>()
        var actualWidth = 0
        var androidFont = 0f
        var composeDensity = 0f
        var composeFont = 0f
        compose.setContent {
            val configuration = LocalContext.current.resources.configuration
            val density = LocalDensity.current
            SideEffect {
                actualWidth = configuration.screenWidthDp
                androidFont = configuration.fontScale
                composeDensity = density.density
                composeFont = density.fontScale
            }
            DikoraTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize()) {
                    AiPrivacyStatusCard(status, provider, { actions.add("provider") }, { actions.add("access") })
                }
            }
        }
        compose.runOnIdle {
            assertEquals(width, actualWidth)
            assertEquals(font, androidFont, 0f)
            assertEquals(1f, composeDensity, 0f)
            assertEquals(font, composeFont, 0f)
            assertTrue(actions.isEmpty())
        }
        val summary = compose.onNodeWithTag("dv_ai_privacy_summary").assertIsDisplayed().assertHasNoClickAction()
        val providerAction = compose.onNodeWithTag("dv_ai_provider")
        val accessAction = compose.onNodeWithTag("dv_ai_access")
        listOf(providerAction, accessAction).forEach {
            it.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        listOf(summary, providerAction, accessAction).forEach {
            val visible = it.getBoundsInRoot()
            val full = it.getUnclippedBoundsInRoot()
            assertEquals((full.right - full.left).value, (visible.right - visible.left).value, 1f)
            assertEquals((full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
        }
        val statusBounds = summary.getBoundsInRoot()
        val providerBounds = providerAction.getBoundsInRoot()
        val accessBounds = accessAction.getBoundsInRoot()
        assertTrue(statusBounds.bottom <= providerBounds.top && statusBounds.bottom <= accessBounds.top)
        assertTrue(providerBounds.right <= accessBounds.left)
        assertEquals(
            (providerBounds.right - providerBounds.left).value,
            (accessBounds.right - accessBounds.left).value, 1f
        )
        listOf(status, provider, "Доступ").forEach(::assertCompleteLabel)

        providerAction.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(listOf("provider"), actions) }
        accessAction.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(listOf("provider", "access"), actions) }
    }

    private fun assertCompleteLabel(label: String) {
        val node = compose.onNode(
            hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true
        ).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(label, layout.layoutInput.text.text)
        assertTrue(layout.lineCount > 0)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
        assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertTrue(layout.multiParagraph.width <= layout.layoutInput.constraints.maxWidth)
    }
}
