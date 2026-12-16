package ru.dikora.app.ui

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityStorage
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityDraftSaveClaimUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unconfirmedWriteThatReachedStorageDoesNotClaimOriginalWasUnchanged() {
        val storage = renderEditor(uncertain = true)
        requestManualSave()
        assertTrue(storage.currentVersion > INITIAL_VERSION)
        compose.onNodeWithText("Не удалось подтвердить сохранение · проверь черновик перед повтором").assertExists()
        compose.onNodeWithText("Не сохранено · исходные данные оставлены без изменений").assertDoesNotExist()
    }

    @Test fun definiteRejectionKeepsExistingDraftAndShowsNotSaved() {
        val storage = renderEditor(uncertain = false)
        requestManualSave()
        assertEquals(INITIAL_VERSION, storage.currentVersion)
        compose.onNodeWithText("Не сохранено · исходные данные оставлены без изменений").assertExists()
    }

    private fun requestManualSave() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Сохранить личный черновик")).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Сохранить личный черновик").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(FIXTURE_RESULT)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun renderEditor(uncertain: Boolean): SaveFixture {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveFixture(uncertain)
        val repository = CommunityRepository(storage, CommunityPhotoStore(context))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                CommunityScreen(repository, emptyList(), emptyList(), initialDraftId = ID, onBack = {})
            }
        }
        return storage
    }

    private class SaveFixture(private val uncertain: Boolean) : CommunityStorage {
        private val state = AtomicReference(CommunitySnapshot(drafts = listOf(
            CommunityDraft(id = ID, title = "Локальный материал", body = "Тестовый текст",
                createdAt = INITIAL_VERSION, updatedAt = INITIAL_VERSION)
        )))
        val currentVersion get() = state.get().drafts.single().updatedAt
        override fun load() = CommunityLoadResult.Success(state.get())
        override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
            val before = state.get()
            val candidate = transform(before)
            if (candidate == before) return CommunityWriteResult.Saved(before)
            if (uncertain) state.set(candidate)
            return CommunityWriteResult.Failure(FIXTURE_RESULT, uncertain = uncertain)
        }
    }

    private companion object {
        const val ID = "community-claim-fixture"
        const val INITIAL_VERSION = 10L
        const val FIXTURE_RESULT = "Тестовый результат локального хранилища"
    }
}
