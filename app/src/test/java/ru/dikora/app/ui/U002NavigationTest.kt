package ru.dikora.app.ui

import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.ReferenceFavoriteAction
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

import androidx.compose.ui.unit.dp

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
class U002NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun exercise() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-FISH").performScrollTo().performClick()
        val tag = "u002-favorites"
        compose.waitUntil(15000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assertIsNotSelected().performClick()
        compose.onNodeWithTag(tag).assertIsSelected().performClick()
        compose.onNodeWithTag("release-v106-reference-back").performClick()
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performScrollTo().assertIsDisplayed()
    }

    @Test fun fishAndBack() = exercise()

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun largeTextFishAndBack() = exercise()

    @Test
    fun favoriteRoundTripPreservesNote() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        val assets = AssetKnowledgeCatalogProvider(context)
        val id = assets.load().getOrThrow().articles.first {
            it.category == KnowledgeCategory.FISH && !it.isArchived
        }.id
        fun open() = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context),
            SharedPreferencesKnowledgePersonalStorage(context), assets)
        val repository = open()
        val note = "Заметка для проверки"
        repository.saveNote(id, note).getOrThrow()
        compose.setContent { ReferenceFavoriteAction(repository, id) }
        val action = compose.onNodeWithTag("u002-favorite-action")
        fun waitFor(label: String) {
            compose.waitUntil(15000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().size == 1 }
        }
        action.assertHeightIsAtLeast(48.dp).performClick()
        waitFor("Добавить в избранное")
        action.performClick()
        waitFor("Удалить из избранного")
        check(open().loadPersonalRecord(id).getOrThrow().let { it.isFavorite && it.note == note })
        action.performClick()
        waitFor("Добавить в избранное")
        check(open().loadPersonalRecord(id).getOrThrow().let { !it.isFavorite && it.note == note })
    }

    @Test
    fun gridCaptionFitsInsideCard() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val assets = AssetKnowledgeCatalogProvider(compose.activity.applicationContext)
        val bird = assets.load().getOrThrow().articles.first { it.title == "Бекас" && !it.isArchived }
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v102-tab-REFERENCE").performClick()
        compose.onNodeWithTag("release-v102-reference-ANIMALS").performScrollTo().performClick()
        val card = "release-v1-species-" + bird.id
        compose.waitUntil(60000) { compose.onAllNodesWithTag(card).fetchSemanticsNodes().size == 1 }
        val caption = compose.onNode(hasText(bird.category.label) and hasAnyAncestor(hasTestTag(card)), true)
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        caption.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            check(it(results))
        }
        check(!results.single().hasVisualOverflow)
        check(caption.getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag(card).getUnclippedBoundsInRoot().bottom)
    }
}
