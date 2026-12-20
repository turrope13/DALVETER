package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StarterOfflineMapCatalogNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun starterMapOpensLocalCatalogWithoutEnablingOnlineMaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val originalWelcome = store.hasCompletedWelcome
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val originalNetwork = mapNetwork.all.toMap()
        assertFalse(mapNetwork.getBoolean("enabled", false))
        store.hasCompletedWelcome = true
        try {
            compose.setContent { DikoraApp() }
            // The closed drawer still composes tabs; only the bottom bar has a Profile sibling.
            fun bottomTab(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
                (hasText(name) or hasContentDescription(name)) and
                hasAnySibling(hasText("Профиль") or hasContentDescription("Профиль"))
            await("home navigation", bottomTab("Главная")).assertIsSelected()
            val map = compose.onNode(bottomTab("Карта"))
            map.assertIsNotSelected().assertIsDisplayed().performTouchInput { click() }
            val overview = hasText("Обзор · не для навигации · Natural Earth")
            await("starter map", overview).assertIsDisplayed()
            map.assertIsSelected()
            val title = hasText("Локальный каталог карт")
            compose.onNode(title).assertDoesNotExist()

            val button = hasText("Открыть локальные карты") and hasClickAction() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
            await("named local-map action", button).assertIsDisplayed().assertIsEnabled()
                .assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.RequestFocus))
                .performTouchInput { click() }
            await("open local catalog", title).assertIsDisplayed()
            compose.onNode(hasText("Открыть MBTiles офлайн") and hasClickAction()).assertIsDisplayed()
            compose.onNode(hasText("Импорт .map") and hasClickAction()).assertIsDisplayed()
            assertEquals(originalNetwork, mapNetwork.all.toMap())

            compose.onNode(hasText("Готово") and hasClickAction()).assertIsDisplayed()
                .performTouchInput { click() }
            compose.onNode(title).assertDoesNotExist()
            compose.onNode(overview).assertIsDisplayed()
            assertEquals(originalNetwork, mapNetwork.all.toMap())
        } finally {
            store.hasCompletedWelcome = originalWelcome
        }
    }

    private fun await(stage: String, matcher: SemanticsMatcher): SemanticsNodeInteraction {
        try {
            compose.waitUntil(10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Starter map timed out at $stage: $matcher", timeout)
        }
        return compose.onNode(matcher)
    }
}
