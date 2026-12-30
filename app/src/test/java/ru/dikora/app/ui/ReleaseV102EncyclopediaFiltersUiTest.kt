package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
import ru.dikora.app.ui.screens.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], fontScale = 2.0f,
    qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102EncyclopediaFiltersUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun assertActualConfiguration() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2.0f, configuration.fontScale, 0.001f)
    }

    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun awaitTag(tag: String) = compose.waitUntil(60_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1
    }
    private fun awaitEmpty() {
        compose.waitUntil(60_000) {
            compose.onAllNodesWithText("Ничего не найдено.").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Ничего не найдено.").assertIsDisplayed()
    }
    private fun openCategory(category: KnowledgeCategory) {
        val tag = "release-v1-category-filter-${category.name}"
        node("release-v1-filter-bar").performScrollToNode(hasTestTag(tag))
        node(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .assertIsNotSelected().performClick()
        // The lazy row can remeasure while the keyed result list changes. Independently
        // materialize the same chip again rather than asserting against the pre-click item.
        node("release-v1-filter-bar").assertIsDisplayed().performScrollToNode(hasTestTag(tag))
        node(tag).assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .assertIsSelected()
    }

    private fun articleRow(id: String): SemanticsNodeInteraction {
        awaitTag("release-v1-species-list")
        val tag = "release-v1-species-$id"
        node("release-v1-species-list").performScrollToNode(hasTestTag(tag))
        return node(tag).assertIsDisplayed()
    }

    @Test fun actualShellCategoryAndQuerySurviveDetailBackAt320dp200Percent() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        assertActualConfiguration()
        val context = compose.activity.applicationContext
        assertEquals(PreferenceWriteResult.CONFIRMED, LocalStore(context).saveHomeRegion("RU-MOS"))
        val repository = KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(context),
            SharedPreferencesKnowledgePersonalStorage(context),
            AssetKnowledgeCatalogProvider(context),
        )
        val entries = (repository.loadPublicCatalog() as KnowledgeLoadResult.Success).entries
        val animals = releaseV1Species(entries, ReleaseV1Tab.ANIMALS)
        val bird = animals.filter { it.article.category == KnowledgeCategory.BIRDS }
            .sortedBy { it.article.id != "bird-capercaillie" }
            .first { candidate ->
                releaseV1Species(entries, ReleaseV1Tab.ANIMALS, candidate.article.title)
                    .none { it.article.category == KnowledgeCategory.MAMMALS }
            }.article
        compose.setContent { DikoraApp() }
        node("release-v102-tab-REFERENCE").performClick()
        node("release-v102-reference-ANIMALS").performScrollTo().performClick()
        awaitTag("release-v1-filter-bar")
        openCategory(KnowledgeCategory.MAMMALS)
        node("release-v1-search").performTextInput(bird.title)
        awaitEmpty()
        openCategory(KnowledgeCategory.BIRDS)
        articleRow(bird.id).performClick()
        awaitTag("release-v1-detail")
        node("release-v1-detail-back").performClick()
        awaitTag("release-v1-filter-bar")
        node("release-v1-filter-bar").performScrollToNode(hasTestTag("release-v1-category-filter-BIRDS"))
        node("release-v1-category-filter-BIRDS").assertIsSelected()
        node("release-v1-search").assertTextContains(bird.title, substring = true)
        articleRow(bird.id).assertHasClickAction()
    }

    @Test fun mountedFishBrowserUsesSpeciesNotGeneralRulesAndResetsFilterOnRegionChange() {
        assertActualConfiguration()
        val context = compose.activity.applicationContext
        val repository = KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(context),
            SharedPreferencesKnowledgePersonalStorage(context),
            AssetKnowledgeCatalogProvider(context),
        )
        val entries = (repository.loadPublicCatalog() as KnowledgeLoadResult.Success).entries
        val fish = releaseV1Species(entries, ReleaseV1Tab.FISH)
        val pike = fish.single { it.article.id == "fish-pike" }.article
        val burbot = fish.single { it.article.id == "fish-burbot" }.article
        assertEquals(RegionalFishingReferenceState.HAS_SPECIES_NOTICE,
            regionalFishingSpeciesReferenceState(burbot.id, "RU-MOS"))
        assertEquals(RegionalFishingReferenceState.REGION_GENERAL_ONLY,
            regionalFishingSpeciesReferenceState(pike.id, "RU-MOS"))
        val withNotice = fish.filter { regionalFishingSpeciesReferenceState(it.article.id, "RU-MOS") ==
            RegionalFishingReferenceState.HAS_SPECIES_NOTICE }
        val withoutNotice = fish.filterNot { it in withNotice }
        assertTrue(withNotice.isNotEmpty())
        assertTrue(withoutNotice.isNotEmpty())
        assertEquals(withNotice + withoutNotice, prioritizeRegionalFishingReferences(fish, "RU-MOS"))
        assertEquals(fish, prioritizeRegionalFishingReferences(fish, "RU-AMU"))
        // Confirm this query would show pike, but no species-specific Moscow cards.
        val generalOnly = withoutNotice
            .filter { regionalFishingSpeciesReferenceState(it.article.id, "RU-MOS") ==
                RegionalFishingReferenceState.REGION_GENERAL_ONLY }
            .sortedBy { it.article.id != pike.id }
            .first { candidate ->
                releaseV1Species(entries, ReleaseV1Tab.FISH, candidate.article.title)
                    .none { regionalFishingSpeciesReferenceState(it.article.id, "RU-MOS") ==
                        RegionalFishingReferenceState.HAS_SPECIES_NOTICE }
            }.article
        val region = mutableStateOf("RU-MOS")
        compose.setContent {
            MaterialTheme {
                ReleaseV102SpeciesBrowser(repository, ReleaseV1Tab.FISH, region.value) {
                    ReleaseV1FishingRules(it, region.value)
                }
            }
        }
        awaitTag("release-v1-species-list")
        node("release-v1-species-list").performScrollToIndex(0)
        // The first row, not merely a row found by scrolling, has species evidence.
        node("release-v1-species-${withNotice.first().article.id}").assertIsDisplayed()
            .assertTextContains("Региональная справка", substring = true)
        node("release-v1-search").performTextInput(pike.title)
        articleRow(pike.id).assert(!hasText("Региональная справка", substring = true))
        node("release-v1-search").performTextReplacement(generalOnly.title)
        articleRow(generalOnly.id).assert(!hasText("Региональная справка", substring = true))
        node("release-v1-regional-only-filter").assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp).performClick().assertIsSelected()
        awaitEmpty() // a completed empty result, not an uncomposed lazy item
        compose.runOnIdle { region.value = "RU-AMU" }
        articleRow(generalOnly.id).assert(!hasText("Региональная справка", substring = true))
        node("release-v1-regional-only-filter").assertDoesNotExist()
        compose.runOnIdle { region.value = "RU-MOS" }
        awaitTag("release-v1-regional-only-filter")
        node("release-v1-regional-only-filter").assertIsNotSelected()
        articleRow(generalOnly.id).assert(!hasText("Региональная справка", substring = true))
        node("release-v1-search").performTextReplacement(burbot.title)
        node("release-v1-regional-only-filter").performClick().assertIsSelected()
        articleRow(burbot.id).assertTextContains("Региональная справка", substring = true)
        articleRow(burbot.id).performClick()
        awaitTag("release-v1-detail")
        node("release-v1-detail-back").performClick()
        awaitTag("release-v1-regional-only-filter")
        node("release-v1-regional-only-filter").assertIsSelected()
        node("release-v1-search").assertTextContains(burbot.title, substring = true)
        articleRow(burbot.id).assertTextContains("Региональная справка", substring = true)
    }
}
