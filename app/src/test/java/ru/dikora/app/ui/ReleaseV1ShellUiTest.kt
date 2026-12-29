package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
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
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.screens.ReleaseV1Shell
import ru.dikora.app.ui.screens.ReleaseV1Tab
import ru.dikora.app.ui.screens.releaseV1Species

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1ShellUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun repository(): KnowledgeRepository {
        val context = compose.activity.applicationContext
        val personalMustNotBeAccessed = object : KnowledgePersonalStorage {
            override fun load(): KnowledgePersonalLoadResult = error("V1 public reading accessed personal records")
            override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult =
                error("V1 public reading modified personal records")
        }
        return KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context),
            personalMustNotBeAccessed, AssetKnowledgeCatalogProvider(context))
    }

    private fun catalog(repo: KnowledgeRepository) = (repo.loadPublicCatalog() as KnowledgeLoadResult.Success).entries

    @Test fun bundledSpeciesScopesExcludeRetiredForeignAndAmbiguousRows() {
        val all = catalog(repository())
        val animals = releaseV1Species(all, ReleaseV1Tab.ANIMALS)
        val fish = releaseV1Species(all, ReleaseV1Tab.FISH)
        assertTrue("Animal encyclopedia must be populated from actual asset", animals.isNotEmpty())
        assertTrue("Fish encyclopedia must be populated from actual asset", fish.isNotEmpty())
        val animalCategories = setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS,
            KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES)
        assertTrue(animals.all { it.article.category in animalCategories })
        assertTrue(fish.all { it.article.category == KnowledgeCategory.FISH })
        assertTrue((animals + fish).all { it.article.isOfflineAvailable && !it.article.isArchived &&
            it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN })
        assertTrue(animals.map { it.article.id }.toSet().intersect(fish.map { it.article.id }.toSet()).isEmpty())
        assertTrue(releaseV1Species(all, ReleaseV1Tab.MAP).isEmpty())
        assertTrue(releaseV1Species(all, ReleaseV1Tab.GROUNDS).isEmpty())
        assertTrue(releaseV1Species(all, ReleaseV1Tab.PREPARATION).isEmpty())
        val original = fish.first()
        fun entry(id: String, transform: KnowledgeArticle.() -> KnowledgeArticle): KnowledgeEntry =
            KnowledgeEntry(original.article.copy(id = id).transform(), KnowledgePersonalRecord(id))
        val bad = listOf(
            entry("retired") { copy(isArchived = true) },
            entry("withdrawn") { copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN) },
            entry("network-only") { copy(isOfflineAvailable = false) },
            entry("other-category") { copy(category = KnowledgeCategory.PLANTS) },
            entry("duplicate") { this },
            entry("duplicate") { copy(title = "Duplicate disagreement") },
            KnowledgeEntry(original.article.copy(id = "mismatched-id"), KnowledgePersonalRecord("other-id")),
        )
        assertTrue(releaseV1Species(bad, ReleaseV1Tab.FISH).isEmpty())
        assertTrue(releaseV1Species(all, ReleaseV1Tab.FISH, original.article.title)
            .any { it.article.id == original.article.id })
        println("RELEASE_V1_SPECIES_SCOPE_OK animals=${animals.size} fish=${fish.size} badRows=${bad.size}")
    }

    @Test fun fiveTabsReachSpeciesDetailsAndIndependentRoutes() {
        val repo = repository()
        val all = catalog(repo)
        val animals = releaseV1Species(all, ReleaseV1Tab.ANIMALS)
        val fish = releaseV1Species(all, ReleaseV1Tab.FISH)
        assertTrue(animals.isNotEmpty()); assertTrue(fish.isNotEmpty())
        compose.setContent {
            MaterialTheme {
                ReleaseV1Shell(
                    repository = repo,
                    mapContent = { toGrounds -> Button(onClick = toGrounds) { Text("map-route-fixture") } },
                    groundsContent = { toMap -> Button(onClick = toMap) { Text("grounds-route-fixture") } },
                    preparationContent = { Text("preparation-route-fixture") },
                    animalRulesContent = { Text("animal-rules-fixture") },
                    fishRulesContent = { Text("fish-rules-fixture") },
                )
            }
        }
        fun awaitTag(tag: String) {
            compose.waitUntil(60_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1 }
        }
        fun tab(tab: ReleaseV1Tab) = compose.onNodeWithTag("release-v1-tab-" + tab.name)
        awaitTag("release-v1-species-list")
        val tabs = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        compose.onAllNodes(tabs).assertCountEquals(5)
        ReleaseV1Tab.entries.forEach { tab(it).assertIsDisplayed().assertHeightIsAtLeast(48.dp) }
        tab(ReleaseV1Tab.ANIMALS).assertIsSelected()
        fun openFirst(entry: KnowledgeEntry, ruleMarker: String) {
            val tag = "release-v1-species-" + entry.article.id
            awaitTag(tag)
            compose.onNodeWithTag(tag).assertIsDisplayed().performClick()
            awaitTag("release-v1-detail")
            compose.onNodeWithText(entry.article.title).assertIsDisplayed()
            // Rule section is in the actual reader scroll, not a navigation destination.
            compose.onNodeWithText(ruleMarker).assertExists()
            compose.onNodeWithTag("release-v1-detail-back").performClick()
            awaitTag("release-v1-species-list")
        }
        openFirst(animals.first(), "animal-rules-fixture")
        tab(ReleaseV1Tab.FISH).performClick()
        tab(ReleaseV1Tab.FISH).assertIsSelected()
        awaitTag("release-v1-species-list")
        val search = compose.onNodeWithTag("release-v1-search")
        search.performTextInput(fish.last().article.title)
        openFirst(fish.last(), "fish-rules-fixture")
        tab(ReleaseV1Tab.MAP).performClick()
        compose.onNodeWithText("map-route-fixture").assertIsDisplayed().performClick()
        tab(ReleaseV1Tab.GROUNDS).assertIsSelected()
        compose.onNodeWithText("grounds-route-fixture").assertIsDisplayed().performClick()
        tab(ReleaseV1Tab.MAP).assertIsSelected()
        tab(ReleaseV1Tab.PREPARATION).performClick()
        compose.onNodeWithText("preparation-route-fixture").assertIsDisplayed()
        listOf("Главная", "Выезд", "Инструменты", "Ещё", "Дневник", "Профиль", "Помощник").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        println("RELEASE_V1_SHELL_OK tabs=5 speciesReaders=2 mapGroundsCrossRoutes=2 preparation=1 routeFixtures=3")
    }
}
