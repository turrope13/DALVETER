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
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2.0f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class R62IndexTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private fun waitFor(tag: String) {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun open(dark: Boolean) {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val store = ru.dikora.app.data.LocalStore(compose.activity.applicationContext)
        store.saveDarkTheme(dark)
        assertEquals(dark, store.isDarkTheme)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-NATURE").performScrollTo().performClick()
        waitFor("r62-open")
        compose.onNodeWithTag("r62-open").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        waitFor("r62-saved")
    }

    @Test fun narrowDarkGroupsAndEmptyResults() {
        open(true)
        val list = compose.onNodeWithTag("r62-groups")
        for (group in listOf("PLANTS", "FUNGI", "GUIDES", "GEAR", "INSECTS")) {
            list.performScrollToNode(hasTestTag("r62-$group"))
            compose.onNodeWithTag("r62-$group").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("r62-INSECTS").performClick()
        compose.onNodeWithTag("r62-search").performTextInput("несуществующийвид")
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Ничего не найдено").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
    fun normalLightFavoriteAndNote() {
        open(false)
        compose.onNodeWithTag("r62-groups").performScrollToNode(hasTestTag("r62-GEAR"))
        compose.onNodeWithTag("r62-GEAR").performClick()
        compose.onNodeWithTag("r62-search").performTextInput("палатка")
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Палатка").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Палатка").performClick()
        waitFor("r62-star")
        compose.onNodeWithTag("r62-star").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Убрать из избранного").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("r62-note").performScrollTo().performTextInput("Проверить дуги")
        compose.onNodeWithTag("r62-save").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("r62-save") and isNotEnabled()).fetchSemanticsNodes().isNotEmpty() }
        repeat(2) { compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
        waitFor("r62-saved")
        compose.onNodeWithTag("r62-groups").performScrollToNode(hasTestTag("r62-saved"))
        compose.onNodeWithTag("r62-saved").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Палатка").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Палатка").performClick()
        waitFor("r62-note")
        compose.onNodeWithTag("r62-note").assertTextContains("Проверить дуги")
        compose.onNodeWithText("Убрать из избранного").assertExists()
    }

    @Test fun typoDoesNotConflateNames() {
        assertTrue(ru.dikora.app.ui.screens.r62Near("Палатак", "палатка"))
        assertFalse(ru.dikora.app.ui.screens.r62Near("лось", "лосось"))
    }
}
