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
import ru.dikora.app.ui.screens.NATURE_OBSERVATION_NOTICE

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2.0f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV109NatureLibraryUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun activeNatureLibraryShowsExactReviewedCountsAndValidatedThumbnailAtNative320dp200Percent() {
        assertTrue("This test requires the active NEXT shell", BuildConfig.DALVETER_RELEASE_NEXT)
        val cfg = compose.activity.resources.configuration
        assertEquals(320, cfg.screenWidthDp)
        assertEquals(2.0f, cfg.fontScale, 0.001f)

        compose.setContent { DikoraApp() }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        compose.onNodeWithTag("release-v102-tab-REFERENCE").assertIsDisplayed().performClick()
        compose.onNodeWithTag("release-v102-reference-NATURE").performScrollTo()
            .assertIsDisplayed().performClick()
        compose.onNodeWithText("Природа и библиотека").performScrollTo()
            .assertIsDisplayed().assert(heading)
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-FUNGI").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Подборка с редакционной проверкой · 25 материалов. Остальная часть каталога уточняется.")
            .performScrollTo().assertIsDisplayed()
        val counts = mapOf(KnowledgeCategory.PLANTS to 6, KnowledgeCategory.FUNGI to 6, KnowledgeCategory.SEASONAL to 13)
        counts.forEach { (category, count) ->
            val label = if (category == KnowledgeCategory.SEASONAL) "Сезонные наблюдения" else category.label
            compose.onNodeWithTag("nature-${category.name}").performScrollTo()
                .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()
                .assertTextEquals("$label · $count")
        }
        compose.onNodeWithTag("nature-FUNGI").performScrollTo().performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-list").fetchSemanticsNodes().isNotEmpty()
        }
        val list = compose.onNodeWithTag("nature-list")
        val warning = "Только для наблюдений. Не определяйте съедобность по карточкам."
        list.performScrollToNode(hasText(warning))
        compose.onNodeWithText(warning).assertIsDisplayed()
        compose.onNodeWithTag("nature-search").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .performTextReplacement("белый гриб")
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-list").fetchSemanticsNodes().isNotEmpty()
        }
        val rowTag = "nature-item-fungi-porcini"
        list.performScrollToNode(hasTestTag(rowTag))
        compose.onNodeWithTag(rowTag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assertHasClickAction()

        // In the unmerged tree the tag and image description share a node only for
        // the actual Bitmap Image, not the separate placeholder Box and Icon.
        val acceptedImage = hasTestTag("nature-thumbnail-fungi-porcini") and
            hasContentDescription("Иллюстрация к материалу")
        compose.waitUntil(60_000) {
            compose.onAllNodes(acceptedImage, useUnmergedTree = true).fetchSemanticsNodes().size == 1
        }
        compose.onNode(acceptedImage, useUnmergedTree = true).assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        compose.onNodeWithTag(rowTag).performClick()
        compose.onNodeWithTag("release-v1-detail").assertIsDisplayed()
        compose.onNodeWithText(NATURE_OBSERVATION_NOTICE).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("release-v1-detail-back").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag("nature-search").assertTextContains("белый гриб", substring = false)
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("nature-list").fetchSemanticsNodes().isNotEmpty()
        }
        list.performScrollToNode(hasTestTag(rowTag))
        compose.onNodeWithTag(rowTag).assertIsDisplayed()
    }
}
