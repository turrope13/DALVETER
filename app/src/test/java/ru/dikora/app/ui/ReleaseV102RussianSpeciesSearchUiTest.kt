package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102RussianSpeciesSearchUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun activeReferenceOpensAnimalAndFishDetailsFromInflectedNames() {
        assertTrue("This test requires the active NEXT shell", BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertExists()

        fun openDetail(section: String, query: String, id: String, title: String) {
            compose.onNodeWithTag("release-v102-reference-$section").performClick()
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("release-v1-search").performTextReplacement(query)
            val tag = "release-v1-species-$id"
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithTag("release-v1-search").assertTextContains(query, substring = true)
            compose.onNodeWithTag(tag).performClick()
            compose.waitUntil(60_000) {
                compose.onAllNodesWithTag("release-v1-detail").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithText(title).assertExists()
        }

        openDetail("ANIMALS", "лося", "mammal-moose", "Лось")
        compose.onNodeWithTag("release-v1-detail-back").performScrollTo().performClick()
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        openDetail("FISH", "окуня", "fish-perch-eu", "Окунь речной")
    }
}
