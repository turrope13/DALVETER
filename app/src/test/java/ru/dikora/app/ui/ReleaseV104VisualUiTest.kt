package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

/**
 * V106 update: Reference tab opens the 3-card vertical hub first instead of auto-opening Animals.
 * Navigates Hub -> Animals -> Detail -> Back to Animals -> Back to Hub -> Fish.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV104VisualUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun compactEditorialHeroAndPhotoCatalogAreRealNavigation() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("v104-editorial-weather-hero").assertIsDisplayed()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(hasTestTag("release-v2-weather-status") and hasText("Пока нет данных")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("Пока нет данных").assertIsDisplayed()
        compose.onNodeWithTag("v102-open-preparation").assertDoesNotExist()
        compose.onNodeWithText("Новости и изменения").assertIsDisplayed()
        compose.onNodeWithText("Цифровые правила рыболовства").assertIsDisplayed()
        compose.onNodeWithText("Проверка соблюдения правил охоты").assertDoesNotExist()
        for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
            compose.onNodeWithTag("v104-rendered-icon-$tab", useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick().assertIsSelected()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithTag("v104-species-grid").assertIsDisplayed()
        compose.onNodeWithText("Бекас").assertIsDisplayed().performClick()
        compose.onNodeWithTag("release-v1-detail").assertExists()
        compose.onNodeWithTag("release-v1-detail-back").performClick()
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v102-reference-FISH").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithText("Амурская щука").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("v104-species-grid").assertIsDisplayed()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick().assertIsSelected()
        compose.onNodeWithTag("v104-profile-card").assertExists()
        compose.onNodeWithTag("v102-settings-appearance").assertHasClickAction()
        println("V104_VISUAL_CONTRACT_GREEN hero1 firstNews1 renderedIcons5 grid2 profile1")
    }
}
