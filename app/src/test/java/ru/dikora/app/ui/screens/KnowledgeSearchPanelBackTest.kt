package ru.dikora.app.ui.screens

import androidx.activity.ComponentActivity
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

    private fun open(onBack: () -> Unit) {
        val context = compose.activity.applicationContext
        val catalogue = KnowledgeCatalog(1, listOf(
            KnowledgeArticle("fixture", "Тестовый материал", KnowledgeCategory.GUIDES,
                "Кратко", "Описание", null, "", "", "Локальный тест", null,
                KnowledgeSourceStatus.REFERENCE, null, true, 1)
        ))
        val repo = KnowledgeRepository(SharedPreferencesKnowledgeCatalogStorage(context),
            SharedPreferencesKnowledgePersonalStorage(context), KnowledgeCatalogProvider { Result.success(catalogue) })
        val collections = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) { KnowledgeScreen(repo, collections, onBack = onBack) }
        }
        compose.onNodeWithContentDescription("Поиск и фильтры").performClick()
        compose.onNodeWithText("Поиск по энциклопедии").assertExists()
    }
}
