package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.community.*
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V381CommunityReferencePaginationUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun pagesThroughAllPublicReferencesAndCancelKeepsOldId() {
        val original=CommunityDraft(id="search-fixture-draft", title="Заметка", body="Синтетическое содержимое", knowledgeArticleId="missing-link")
        val state=AtomicReference(CommunitySnapshot(drafts=listOf(original)))
        val storage=object : CommunityStorage {
            override fun load()=CommunityLoadResult.Success(state.get())
            override fun update(transform:(CommunitySnapshot)->CommunitySnapshot): CommunityWriteResult = synchronized(state) {
                val next=transform(state.get()); state.set(next); CommunityWriteResult.Saved(next)
            }
        }
        val repo=CommunityRepository(storage,CommunityPhotoStore(ApplicationProvider.getApplicationContext<Context>()))
        val refs=(1..70).map { CommunityReference(CommunityReferenceKind.KNOWLEDGE_ARTICLE,"synthetic-$it","Материал $it","Тестовый статус") } +
            CommunityReference(CommunityReferenceKind.KNOWLEDGE_ARTICLE,"target-id","Ёж тестовый","Тестовый статус")
        compose.setContent {
            var initialId by remember { mutableStateOf<String?>(original.id) }
            DikoraTheme(darkTheme=false) {
                CommunityScreen(repo,refs,emptyList(),initialDraftId=initialId,onInitialDraftConsumed={initialId=null},onBack={})
            }
        }
        compose.waitUntil(20_000){compose.onAllNodesWithText("Редактировать черновик").fetchSemanticsNodes().isNotEmpty()}
        fun openPicker(){compose.onNodeWithText("Материал KNOWLEDGE",substring=true).performScrollTo().performClick()}
        openPicker()
        val search=compose.onNodeWithTag("community-reference-search-KNOWLEDGE_ARTICLE")
        search.assertExists()
        search.performTextReplacement("нет такого названия")
        compose.onNodeWithText("Ничего не найдено").assertExists()
        compose.onNodeWithText("Закрыть выбор").performClick()
        compose.onNodeWithText("ссылка пока недоступна",substring=true).assertExists()
        assertEquals("missing-link",state.get().drafts.single().knowledgeArticleId)
        openPicker()
        compose.onNodeWithText("Найдено: 71 из 71").assertExists()
        val pager=compose.onNodeWithTag("community-reference-page-next")
        repeat(5){ index ->
            pager.assertIsEnabled().performClick()
            compose.onNodeWithText("Страница ${index+2} из 6").assertExists()
        }
        pager.assertIsNotEnabled()
        compose.onNodeWithText("Ёж тестовый").assertExists().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Закрыть выбор").performClick()
        compose.onNodeWithText("ссылка пока недоступна",substring=true).assertExists()
        assertEquals("missing-link",state.get().drafts.single().knowledgeArticleId)
        openPicker()
        search.performTextReplacement("ЕЖ")
        compose.onNodeWithText("Ёж тестовый").assertExists().performClick()
        compose.onNodeWithText("Сохранить личный черновик").performClick()
        compose.waitUntil(20_000){state.get().drafts.single().knowledgeArticleId=="target-id"}
        val saved=state.get().drafts.single()
        assertEquals(original.title,saved.title); assertEquals(original.body,saved.body)
        assertTrue(saved.photoFileNames.isEmpty()); assertEquals(CommunityDraftStatus.DRAFT,saved.status)
    }
}
