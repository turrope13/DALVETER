package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h824dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeSearchPanelBackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun toolbarBackClosesBlankSearchBeforeLeavingCatalogue() {
        var exits = 0
        open { exits++ }
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals("Blank search must close before any navigation away", 0, exits) }
        compose.onNodeWithText("Поиск по энциклопедии").assertDoesNotExist()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test fun androidBackClosesBlankSearchAndKeepsCatalogueVisible() {
        var exits = 0
        open { exits++ }
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Поиск и фильтры").assertExists()
        compose.onNodeWithText("Поиск по энциклопедии").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, exits) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun emptyCyrillicSearchAtTwoHundredPercentCanBeClearedWithoutRemovingOfflineFilter() {
        open(fontScale = 2f) {}
        val offline = hasText("Доступно офлайн") and hasClickAction()
        compose.onNode(offline).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        compose.onNode(hasText("Поиск по энциклопедии") and hasSetTextAction())
            .assertIsDisplayed().performTextReplacement("несуществующий материал")

        val emptyTitle = hasText("Материалы не найдены", substring = false)
        compose.waitUntil(5_000) { compose.onAllNodes(emptyTitle).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("0 материалов", substring = false) and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
        compose.onNode(emptyTitle and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assertExists()
        compose.onNodeWithContentDescription("База знаний", useUnmergedTree = true)
            .assertDoesNotExist()

        compose.onNodeWithText("Очистить только запрос").performScrollTo().assertIsDisplayed().performClick()
        compose.onNode(offline).assertIsSelected()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Тестовый материал", substring = false))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(emptyTitle).assertDoesNotExist()
    }

    private fun open(fontScale: Float? = null, onBack: () -> Unit) {
        val context = compose.activity.applicationContext
        val catalogue = KnowledgeCatalog(1, listOf(
            KnowledgeArticle("fixture", "Тестовый материал", KnowledgeCategory.GUIDES,
                "Кратко", "Описание", null, "", "", "Локальный тест", null,
                KnowledgeSourceStatus.REFERENCE, null, true, 1)
        ))
        val catalogStorage: KnowledgeCatalogStorage = if (fontScale == null) {
            SharedPreferencesKnowledgeCatalogStorage(context)
        } else {
            object : KnowledgeCatalogStorage {
                private var cached: KnowledgeCatalog? = null
                override fun load(): KnowledgeCatalogLoadResult = KnowledgeCatalogLoadResult.Success(cached)
                override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                    check(cached == null && catalog == catalogue) { "Unexpected catalogue replacement in fixture" }
                    cached = catalog
                    return KnowledgeWriteResult.Updated
                }
            }
        }
        val repo = KnowledgeRepository(catalogStorage,
            SharedPreferencesKnowledgePersonalStorage(context), KnowledgeCatalogProvider { Result.success(catalogue) })
        val collections = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
        compose.setContent {
            if (fontScale == null) {
                DikoraTheme(darkTheme = false) { KnowledgeScreen(repo, collections, onBack = onBack) }
            } else {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    DikoraTheme(darkTheme = false) { KnowledgeScreen(repo, collections, onBack = onBack) }
                }
            }
        }
        compose.onNodeWithContentDescription("Поиск и фильтры").performClick()
        compose.onNodeWithText("Поиск по энциклопедии").assertExists()
    }
}
