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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV103DesignUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun swissIdentityAndActionsRemainConsistent() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        fun brand() {
            compose.onAllNodesWithTag("v103-brand-masthead").assertCountEquals(1)
            compose.onNodeWithTag("v103-brand-masthead").assertIsDisplayed()
            compose.onNode(hasText("DALVETER") and hasAnyAncestor(hasTestTag("v103-brand-masthead")),
                useUnmergedTree = true).assertIsDisplayed()
        }
        brand()
        compose.onNodeWithTag("v103-home-outdoor-photo").assertExists()
        compose.onNodeWithTag("v102-open-preparation").assertDoesNotExist()
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        brand()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertExists()
        compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick().assertIsSelected()
        brand()
        listOf("ANIMALS", "FISH", "GENERAL").forEach {
            compose.onNodeWithTag("release-v102-reference-$it").assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick().assertIsSelected()
        brand()
        compose.onNodeWithTag("v102-settings-appearance").assertHasClickAction().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("release-v102-tab-COMMUNITY").performClick().assertIsSelected()
        compose.onAllNodesWithTag("v103-brand-masthead").assertCountEquals(0)
        compose.onNodeWithTag("community-swiss-masthead").assertExists()
        println("V103_DESIGN_CONTRACT_GREEN brands4 community1 images1 targets48")
    }
}
