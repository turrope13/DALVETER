package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102RootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun newTopLevelDestinationsAndIndependentReferenceTabs() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-shell").assertExists()
        val tabs = listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")
        tabs.forEach { compose.onNodeWithTag("release-v102-tab-$it").assertExists().assertHasClickAction() }
        compose.onNodeWithTag("release-v102-tab-HOME").assertIsSelected()
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick().assertIsSelected()
        listOf("ANIMALS", "FISH", "GENERAL").forEach {
            compose.onNodeWithTag("release-v102-reference-$it").assertExists().assertHasClickAction()
        }
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-search").performTextInput("лось")
        compose.waitUntil(60_000) { compose.onAllNodesWithText("Лось", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("release-v102-reference-FISH").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-species-list").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-search").performTextInput("окунь")
        compose.waitUntil(60_000) { compose.onAllNodesWithText("Окунь", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertExists()
        compose.onNodeWithTag("release-v102-tab-COMMUNITY").performClick().assertIsSelected()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick().assertIsSelected()
        println("RELEASE_V102_ROOT_OK tabs=5 references=3 map=1")
    }
}
