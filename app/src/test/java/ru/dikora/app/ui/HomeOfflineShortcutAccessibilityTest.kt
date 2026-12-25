package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

/** A Compose semantics and layout check, not a physical touch or TalkBack check. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeOfflineShortcutAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun offlineMapsShortcutIsAvailableBeforeToolsAndKeepsNetworkOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val oldWelcome = store.hasCompletedWelcome
        val network = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val networkBefore = network.all.toMap()
        assertFalse(network.getBoolean("enabled", false))
        try {
            store.hasCompletedWelcome = true
            var configuredWidth = 0
            var androidFontScale = 0f
            var composeFontScale = 0f
            compose.setContent {
                val configuration = LocalContext.current.resources.configuration
                val density = LocalDensity.current
                SideEffect {
                    configuredWidth = configuration.screenWidthDp
                    androidFontScale = configuration.fontScale
                    composeFontScale = density.fontScale
                }
                Box(Modifier.fillMaxSize().testTag("home-offline-shortcut-viewport")) { DikoraApp() }
            }
            compose.runOnIdle {
                assertEquals(320, configuredWidth)
                assertEquals(2f, androidFontScale, 0f)
                assertEquals(2f, composeFontScale, 0f)
            }
            compose.onNodeWithTag("home-offline-shortcut-viewport").assertWidthIsEqualTo(320.dp)

            val homeList = SemanticsMatcher("Home scroller in any journal mode") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-journal-") == true
            } and hasScrollAction()
            compose.waitUntil(15_000) { compose.onAllNodes(homeList).fetchSemanticsNodes().size == 1 }
            val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
            val homeTab = tab and hasContentDescription("Главная")
            val mapTab = tab and hasContentDescription("Карта")
            fun assertHomeTabSelected() {
                compose.onNode(homeTab).assertIsSelected()
                compose.onNode(mapTab).assertIsNotSelected()
            }
            assertHomeTabSelected()
            compose.onNode(hasContentDescription("Уведомления и обзор") and hasClickAction())
                .assertIsDisplayed().performClick()
            val detailed = hasTestTag("home-detailed-overview") and hasScrollAction()
            compose.waitUntil(15_000) { compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1 }
            val list = compose.onNode(detailed)
            val tools = hasTestTag("home-all-tools") and hasClickAction()
            list.performScrollToNode(tools and hasText("Все инструменты"))
            compose.onNode(tools and hasText("Все инструменты")).assertIsDisplayed()

            for ((tag, label) in listOf("map" to "Карта", "weather" to "Погода", "field" to "Полевой режим")) {
                val primary = hasTestTag("home-primary-$tag") and hasText(label) and hasClickAction()
                list.performScrollToNode(primary)
                compose.onNode(primary).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
            val shortcut = hasTestTag("home-primary-offline") and hasText("Офлайн-карты") and hasClickAction()
            list.performScrollToNode(shortcut)
            compose.onAllNodes(shortcut).assertCountEquals(1)
            compose.onNode(shortcut).performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)

            // Fetch the four siblings together after one scroll, not from four different viewports.
            val priority = listOf("home-primary-map", "home-primary-weather", "home-primary-field", "home-primary-offline")
            val primaryAction = SemanticsMatcher("a tagged primary Home action") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.let(priority::contains) == true
            } and hasClickAction()
            list.performScrollToNode(hasTestTag(priority.first()))
            val primaryNodes = compose.onAllNodes(primaryAction).fetchSemanticsNodes()
            assertEquals(priority.size, primaryNodes.size)
            compose.runOnIdle {
                val byTag = primaryNodes.associateBy { it.config.getOrNull(SemanticsProperties.TestTag) }
                for ((earlierTag, laterTag) in priority.zipWithNext()) {
                    val earlier = byTag.getValue(earlierTag)
                    val later = byTag.getValue(laterTag)
                    assertTrue(
                        "$earlierTag must be above $laterTag",
                        earlier.positionInRoot.y + earlier.size.height <= later.positionInRoot.y,
                    )
                }
            }

            list.performScrollToNode(tools)
            compose.onNodeWithText("Создать маршрут").assertDoesNotExist()
            compose.onNode(tools and hasText("Все инструменты")).performSemanticsAction(SemanticsActions.OnClick)
            val createRoute = hasText("Создать маршрут") and hasClickAction()
            list.performScrollToNode(createRoute)
            compose.onNode(createRoute).performScrollTo().assertIsDisplayed()
            list.performScrollToNode(tools)
            compose.onNode(tools and hasText("Свернуть инструменты")).performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithText("Создать маршрут").assertDoesNotExist()

            list.performScrollToNode(shortcut)
            var handled = false
            compose.onNode(shortcut).performSemanticsAction(SemanticsActions.OnClick) { handled = it() }
            assertTrue("The offline shortcut must expose its Card action", handled)
            val offlineHeading = hasText("Офлайн-центр") and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            compose.waitUntil(15_000) { compose.onAllNodes(offlineHeading).fetchSemanticsNodes().size == 1 }
            compose.onNode(offlineHeading).assertIsDisplayed()
            assertEquals(networkBefore, network.all.toMap())

            compose.onNode(homeTab).assertDoesNotExist()
            compose.onNode(mapTab).assertDoesNotExist()
            val back = hasContentDescription("Назад") and hasClickAction()
            compose.onNode(back).performSemanticsAction(SemanticsActions.OnClick)
            compose.waitUntil(15_000) {
                compose.onAllNodes(homeList).fetchSemanticsNodes().size == 1 ||
                    compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1
            }
            // Back may restore the detailed Home context from which Offline Center was opened.
            // If so, its own Back returns to the new three-block Home.
            if (compose.onAllNodes(detailed).fetchSemanticsNodes().size == 1) {
                list.performScrollToIndex(0)
                compose.onNode(hasContentDescription("Назад") and hasClickAction()).performClick()
            }
            compose.waitUntil(15_000) { compose.onAllNodes(homeList).fetchSemanticsNodes().size == 1 }
            compose.onNode(offlineHeading).assertDoesNotExist()
            assertHomeTabSelected()
            assertEquals(networkBefore, network.all.toMap())
        } finally {
            store.hasCompletedWelcome = oldWelcome
        }
    }
}
