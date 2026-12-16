package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityStorage
import ru.dikora.app.data.community.CommunityVisibility
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityReadyDraftsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun preparedTabShowsLocalPreparedItemFromDefaultDraftsSelection() {
        renderCommunity()
        click("Черновики")
        expectText("Найдено: 1 из 2")
        click("Готово к публикации")
        expectText("Найдено: 1 из 1")
        compose.onNodeWithText(PREPARED).assertExists()
        compose.onNodeWithText(UNPREPARED).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun resetInPreparedTabDoesNotChangeDraftsAllStatusSelectionAtNarrowWidth() {
        renderCommunity()
        click("Черновики")
        expectText("Найдено: 1 из 2")
        click("Все локальные")
        expectText("Найдено: 2 из 2")
        click("Готово к публикации")
        expectText("Найдено: 1 из 1")
        click("Сбросить фильтры")
        expectText("Найдено: 1 из 1")
        click("Черновики")
        expectText("Найдено: 2 из 2")
        compose.onNodeWithText(PREPARED).assertExists()
        compose.onNodeWithText(UNPREPARED).assertExists()
    }

    private fun click(label: String) {
        compose.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun expectText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText(text).assertExists()
    }

    private fun renderCommunity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = object : CommunityStorage {
            private var state = CommunitySnapshot(drafts = listOf(
                CommunityDraft(id = "unprepared-fixture", title = UNPREPARED, body = "Локальная заметка"),
                CommunityDraft(id = "prepared-fixture", title = PREPARED, body = "Локально проверенный материал",
                    status = CommunityDraftStatus.READY_FOR_PUBLICATION, visibility = CommunityVisibility.PREPARED)
            ))
            override fun load() = CommunityLoadResult.Success(state)
            override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
                state = transform(state)
                return CommunityWriteResult.Saved(state)
            }
        }
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                CommunityScreen(repository, emptyList(), emptyList(), onBack = {})
            }
        }
    }

    private companion object {
        const val PREPARED = "Подготовленный материал"
        const val UNPREPARED = "Незавершённый материал"
    }
}
