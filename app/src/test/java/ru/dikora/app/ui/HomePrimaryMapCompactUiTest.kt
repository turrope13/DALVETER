package ru.dikora.app.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h480dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePrimaryMapCompactUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun firstFoldMapTabOpensPlacesWithOneTouchAt200Percent() = checkMapRoute(fromOverview = false)

    @Test fun detailedMapCardStillHasReadableTitleAndOpensPlacesAt200Percent() = checkMapRoute(fromOverview = true)

    private fun checkMapRoute(fromOverview: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val originalWelcome = store.hasCompletedWelcome
        val network = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val originalNetwork = network.all.toMap()
        assertFalse("The guest fixture must not have consented to online maps", network.getBoolean("enabled", false))
        // Same saved guest onboarding seam as the existing full-app navigation tests.
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
        try {
            lateinit var preset: Configuration
            compose.setContent {
                val actual = LocalConfiguration.current
                preset = actual
                val largeText = Configuration(actual).apply { fontScale = 2f }
                CompositionLocalProvider(
                    LocalConfiguration provides largeText,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                ) {
                    Box(Modifier.fillMaxSize().testTag("compact-home-map-host")) { DikoraApp() }
                }
            }

            val homeList = hasTestTag("home-journal-CREATE")
            await("clean Home", homeList).assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(320, preset.screenWidthDp)
                assertEquals(480, preset.screenHeightDp)
            }
            compose.onNodeWithTag("compact-home-map-host").assertWidthIsEqualTo(320.dp)

            val mapTag = hasTestTag("home-primary-map")
            val primary = mapTag and hasText("Карта") and hasClickAction()
            val toolbar = hasContentDescription("Поиск населённого пункта") and hasClickAction()
            compose.onNode(toolbar).assertDoesNotExist()
            if (!fromOverview) {
                val mapTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
                    (hasText("Карта") or hasContentDescription("Карта")) and hasClickAction()
                val tab = await("first-fold Map tab", mapTab).assertIsDisplayed().assertIsEnabled()
                    .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                val node = tab.fetchSemanticsNode()
                val visible = node.boundsInRoot
                assertEquals(node.positionInRoot.x, visible.left, 1f)
                assertEquals(node.positionInRoot.y, visible.top, 1f)
                assertEquals(node.size.width.toFloat(), visible.width, 1f)
                assertEquals(node.size.height.toFloat(), visible.height, 1f)
                // No scroll, semantics click, fallback route, or second tap.
                tab.performTouchInput { click() }
                await("Places toolbar after Map tab tap", toolbar).assertIsDisplayed().assertIsEnabled()
                tab.assertIsSelected()
                assertEquals(originalNetwork, network.all.toMap())
                return
            }
            // The former Home map card is intentionally relocated, not removed.
            compose.onNode(hasContentDescription("Уведомления и обзор") and hasClickAction())
                .assertIsDisplayed().performClick()
            val detailed = hasTestTag("home-detailed-overview")
            await("detailed Home overview", detailed).performScrollToNode(primary)
            val card = await("preserved overview map card", primary).performScrollTo()
                .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val measured = card.fetchSemanticsNode()
            val visible = measured.boundsInRoot
            assertEquals(measured.positionInRoot.x, visible.left, 1f)
            assertEquals(measured.positionInRoot.y, visible.top, 1f)
            assertEquals("Primary card horizontally clipped", measured.size.width.toFloat(), visible.width, 1f)
            assertEquals("Primary card vertically clipped", measured.size.height.toFloat(), visible.height, 1f)

            val title = compose.onNode(hasText("Карта") and hasAnyAncestor(mapTag) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            title.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                assertTrue("Primary title has no measured layout", it(layouts))
            }
            val layout = layouts.single()
            assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
            // hasVisualOverflow is a known Compose false positive for text that fits
            // (muviss-kmp#1240; reproduced on this suite at fontScale=2 — same fix as
            // WeatherCityPilotReadingsUiTest): assert real truncation instead of the flag.
            val intrinsicTooWide =
                layout.multiParagraph.width > layout.layoutInput.constraints.maxWidth
            val lastLineCut = layout.lineCount > 0 &&
                layout.getLineEnd(layout.lineCount - 1, visibleEnd = true) < layout.layoutInput.text.length
            assertFalse(
                "Primary title text overflows (intrinsicWidth=${layout.multiParagraph.width}" +
                    " maxWidth=${layout.layoutInput.constraints.maxWidth} lastLineCut=$lastLineCut)",
                intrinsicTooWide || lastLineCut || layout.didOverflowHeight,
            )

            card.performTouchInput { click() }
            await("Places toolbar after the Home tap", toolbar).assertIsDisplayed().assertIsEnabled()
            compose.onNode(primary).assertDoesNotExist()
            assertEquals(originalNetwork, network.all.toMap())
        } finally {
            store.hasCompletedWelcome = originalWelcome
        }
    }

    private fun await(stage: String, matcher: SemanticsMatcher): SemanticsNodeInteraction {
        try {
            compose.waitUntil(10_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Compact Home → Map timed out at $stage", timeout)
        }
        return compose.onNode(matcher)
    }
}
