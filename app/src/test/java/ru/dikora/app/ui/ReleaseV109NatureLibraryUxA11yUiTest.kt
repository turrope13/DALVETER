package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.knowledge.KnowledgeCategory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2.0f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV109NatureLibraryUxA11yUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun activeNatureLibraryExposesHeadingsWarningsTargetsAndSearchAtNative320dp200Percent() {
        assertTrue("This test requires the active NEXT shell", BuildConfig.DALVETER_RELEASE_NEXT)
        val cfg = compose.activity.resources.configuration
        assertEquals(320, cfg.screenWidthDp)
        assertEquals(2.0f, cfg.fontScale, 0.001f)

        compose.setContent { DikoraApp() }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.onNodeWithTag("release-v102-tab-REFERENCE").assertIsDisplayed().performClick()
        compose.onNodeWithTag("release-v102-reference-NATURE").performScrollTo()
            .assertIsDisplayed().performClick()
        compose.onNodeWithText("Природа и библиотека").performScrollTo().assertIsDisplayed().assert(heading)
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-FUNGI").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Подборка с редакционной проверкой · 25 материалов. Остальная часть каталога уточняется.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("nature-FUNGI").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-list").fetchSemanticsNodes().isNotEmpty()
        }

        val list = compose.onNodeWithTag("nature-list")
        val category = KnowledgeCategory.FUNGI.label
        val warning = "Только для наблюдений. Не определяйте съедобность по карточкам."
        list.performScrollToNode(hasText(category))
        compose.onNodeWithText(category).assertIsDisplayed().assert(heading)
        list.performScrollToNode(hasText(warning))
        compose.onNodeWithText(warning).assertIsDisplayed()

        compose.onNodeWithTag("nature-search").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .performTextReplacement("белый гриб")
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-list").fetchSemanticsNodes().isNotEmpty()
        }
        list.performScrollToNode(hasTestTag("nature-item-fungi-porcini"))
        compose.onNodeWithTag("nature-item-fungi-porcini")
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()

        compose.onNodeWithTag("nature-back").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("nature-FUNGI").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("nature-hub-back").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertExists()
        compose.onNodeWithTag("release-v102-tab-REFERENCE").assertIsSelected()
    }
}
