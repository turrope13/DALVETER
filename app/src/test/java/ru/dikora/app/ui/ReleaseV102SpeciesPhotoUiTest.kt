package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.knowledge.*

/**
 * V106 update: Reference tab opens the 3-card vertical hub (displaying selected profile region RU-MOS),
 * then drills into Animals -> Moose -> Back to Animals -> Back to Hub -> Fish -> Perch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102SpeciesPhotoUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun profileRegionAndIndependentSpeciesDetails() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        assertEquals(PreferenceWriteResult.CONFIRMED, LocalStore(context).saveHomeRegion("RU-MOS"))
        val all = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles
        val moose = all.first { it.title.contains("лось", ignoreCase = true) && it.category == KnowledgeCategory.MAMMALS && !it.isArchived }
        val perch = all.first { it.title.contains("окунь", ignoreCase = true) && it.category == KnowledgeCategory.FISH && !it.isArchived }
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v106-reference-hub").assertIsDisplayed()
        compose.onNodeWithTag("release-v102-profile-region").assertTextContains("Московская область", substring = true)
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v102-profile-region").assertTextContains("Московская область", substring = true)
        compose.onNodeWithTag("release-v1-search").performTextInput("лось")
        val mooseTag = "release-v1-species-" + moose.id
        compose.waitUntil(60_000) { compose.onAllNodesWithTag(mooseTag).fetchSemanticsNodes().size == 1 }
        val moosePreview = compose.onNodeWithTag("v107-species-preview-${moose.id}", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertEquals(4f / 3f, (moosePreview.right - moosePreview.left).value /
            (moosePreview.bottom - moosePreview.top).value, 0.02f)
        compose.onNodeWithTag(mooseTag).performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-detail").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText(moose.title).assertExists()
        compose.onNodeWithText("Сроки и правила охоты").assertExists()
        compose.onNodeWithText("Московская область").assertExists()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("v107-photo-panel").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("v107-photo-indicator").assertTextEquals("1 / 2")
        compose.onNodeWithTag("v107-species-sources-content").assertDoesNotExist()
        compose.onNodeWithTag("v107-species-sources").performScrollTo().performClick()
        compose.onNodeWithTag("v107-species-sources-content").assertExists()
        compose.onNodeWithTag("v107-species-sources").performScrollTo().performClick()
        compose.onNodeWithTag("v107-species-sources-content").assertDoesNotExist()
        compose.onNodeWithTag("release-v1-detail-back").performScrollTo().performClick()
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v102-reference-FISH").performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-search").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("release-v1-search").performTextInput("окунь")
        val perchTag = "release-v1-species-" + perch.id
        compose.waitUntil(60_000) { compose.onAllNodesWithTag(perchTag).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag(perchTag).performClick()
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("release-v1-detail").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText(perch.title).assertExists()
        compose.onNodeWithText("Рыбалка: сроки и правила").assertExists()
        compose.onNodeWithText("Московская область").assertExists()
        println("V102_SPECIES_PROFILE_OK independent=2 profile=RU-MOS")
    }
}
