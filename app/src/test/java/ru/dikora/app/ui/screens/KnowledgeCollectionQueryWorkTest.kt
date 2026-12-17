package ru.dikora.app.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeCollectionQueryWorkTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingCollectionQueryAndFilterDoesNotReadTheCatalogAgain() {
        val entries = CatalogReads(List(686) { index ->
            val id = "article-$index"
            val title = if (index == 2) "Ёрш речной" else "Статья $index"
            KnowledgeEntry(KnowledgeArticle(id, title, KnowledgeCategory.FISH, "", "", null,
                "", "", "", null, KnowledgeSourceStatus.REFERENCE, null, true, 1), KnowledgePersonalRecord(id))
        })
        val collection = KnowledgeCollection("collection", "Подборка", createdAt = 1L, updatedAt = 1L,
            articleIds = listOf("article-19", "article-2", "missing"))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                KnowledgeCollectionDetail(collection, entries, false, null, false,
                    onOpenArticle = {}, onEdit = {}, onDelete = {}, onAddArticles = {},
                    onRemoveArticle = {}, onReorder = {})
            }
        }
        compose.onNodeWithText("Показано: 3 из 3").assertExists()
        val baseline = compose.runOnIdle { entries.reads }
        compose.onNodeWithText("Поиск внутри подборки").performTextInput("ерш")
        compose.onNodeWithText("Показано: 1 из 3").assertExists()
        val afterQuery = compose.runOnIdle { entries.reads }
        compose.onNodeWithText("Не открывали", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Показано: 1 из 3").assertExists()
        val afterFilter = compose.runOnIdle { entries.reads }
        assertEquals("catalogue element reads after query/filter (starts at $baseline)",
            listOf(0, 0), listOf(afterQuery - baseline, afterFilter - afterQuery))
    }

    @Test fun overLimitPasteDoesNotReturnResultsForItsMatchingPrefix() {
        val id = "fish"
        val entry = KnowledgeEntry(KnowledgeArticle(id, "Ёрш речной", KnowledgeCategory.FISH, "", "", null,
            "", "", "", null, KnowledgeSourceStatus.REFERENCE, null, true, 1), KnowledgePersonalRecord(id))
        val collection = KnowledgeCollection("collection", "Подборка", createdAt = 1L, updatedAt = 1L,
            articleIds = listOf(id))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                KnowledgeCollectionDetail(collection, listOf(entry), false, null, false,
                    onOpenArticle = {}, onEdit = {}, onDelete = {}, onAddArticles = {},
                    onRemoveArticle = {}, onReorder = {})
            }
        }
        val search = compose.onNode(hasSetTextAction() and hasText("Поиск внутри подборки"))
        val matchingPrefix = "ерш".padEnd(200, ' ')
        search.performTextReplacement(matchingPrefix)
        compose.onNodeWithText("Показано: 1 из 1").assertExists()

        search.performTextReplacement(matchingPrefix + "щ")
        compose.onNodeWithText("Показано: 0 из 1").assertExists()
        compose.onNodeWithText("Сократите запрос до 200 символов.").assertExists()

        search.performTextReplacement("ёрш")
        compose.onNodeWithText("Показано: 1 из 1").assertExists()
        compose.onNodeWithText("Сократите запрос до 200 символов.").assertDoesNotExist()
    }

    private class CatalogReads(private val entries: List<KnowledgeEntry>) : AbstractList<KnowledgeEntry>() {
        var reads = 0
            private set
        override val size: Int get() = entries.size
        override fun get(index: Int): KnowledgeEntry {
            reads++
            return entries[index]
        }
    }
}
