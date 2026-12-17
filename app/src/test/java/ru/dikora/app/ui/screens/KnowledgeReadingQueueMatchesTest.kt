package ru.dikora.app.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeReadingQueueMatchesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun queryShowsOtherTabMatchesWithoutLosingTheQuery() {
        fun entry(id: String, title: String, viewed: Long?) = KnowledgeEntry(
            KnowledgeArticle(id, title, KnowledgeCategory.FISH, "", "", null, "", "",
                "Тест", null, KnowledgeSourceStatus.REFERENCE, null, true, 1),
            KnowledgePersonalRecord(id, isFavorite = true, lastViewedAt = viewed)
        )
        val entries = listOf(entry("new", "Синтетический лещ", null), entry("seen", "Синтетический ёрш", 1L))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                KnowledgeReadingQueueDialog(entries, null, false, onDismiss = {}, onOpen = {})
            }
        }
        val search = compose.onNode(hasSetTextAction() and hasText("Название или научное имя"))
        search.performTextReplacement("ерш")
        compose.onNodeWithText("Открывали · 1").assertExists()
        compose.onNodeWithText("Совпадений нет. Измени запрос.").assertDoesNotExist()
        compose.onNodeWithText("Показать открывавшиеся материалы").performScrollTo().performClick()
        search.assertTextContains("ерш")
        compose.onNodeWithText("Синтетический ёрш").assertExists()
        compose.onNodeWithText("Синтетический лещ").assertDoesNotExist()

        search.performTextReplacement("лещ")
        compose.onNodeWithText("Показать новые материалы").performScrollTo().performClick()
        search.assertTextContains("лещ")
        compose.onNodeWithText("Синтетический лещ").assertExists()
        compose.onNodeWithText("Синтетический ёрш").assertDoesNotExist()

        search.performTextReplacement("неизвестная запись")
        compose.onNodeWithText("Совпадений нет. Измени запрос.").assertExists()
        compose.onNodeWithText("Показать открывавшиеся материалы").assertDoesNotExist()
        compose.onNodeWithText("Показать новые материалы").assertDoesNotExist()
    }
}
