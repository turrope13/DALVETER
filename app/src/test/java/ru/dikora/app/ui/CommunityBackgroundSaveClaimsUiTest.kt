package ru.dikora.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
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
import ru.dikora.app.data.community.CommunityWriteResult
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityBackgroundSaveClaimsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun uncertainAutosaveDoesNotClaimDraftWasNotSaved() {
        val storage = renderEditor(Claim.AUTOSAVE, uncertain = true)
        editTitle()
        awaitText(RESULT)
        assertEquals(EDITED, storage.draft.title)
        compose.onNodeWithText("Автосохранение не подтверждено · изменения пока в редакторе").assertExists()
        verifyNoRetry(storage, 1)
    }

    @Test fun definitelyRejectedAutosaveKeepsOldTitleAndDisplaysNotSaved() {
        val storage = renderEditor(Claim.AUTOSAVE, uncertain = false)
        editTitle()
        awaitText(RESULT)
        assertEquals(TITLE, storage.draft.title)
        compose.onNodeWithText("Не сохранено · изменения остаются в редакторе").assertExists()
        verifyNoRetry(storage, 1)
    }

    @Test fun uncertainReadyMarkDoesNotClaimPreparationFailed() {
        val storage = renderEditor(Claim.READY, uncertain = true)
        checkPrivacyAndPrepare()
        awaitText(RESULT)
        assertEquals(CommunityDraftStatus.READY_FOR_PUBLICATION, storage.draft.status)
        compose.onNodeWithText("Черновик сохранён; отметка «Подготовлено» не подтверждена").assertExists()
        verifyNoRetry(storage, 2)
    }

    @Test fun definitelyRejectedReadyMarkKeepsSavedDraftUnprepared() {
        val storage = renderEditor(Claim.READY, uncertain = false)
        checkPrivacyAndPrepare()
        awaitText(RESULT)
        assertEquals(CommunityDraftStatus.DRAFT, storage.draft.status)
        compose.onNodeWithText("Черновик сохранён; подготовка не завершена").assertExists()
        verifyNoRetry(storage, 2)
    }

    private fun editTitle() {
        awaitText("Сохранить личный черновик")
        compose.onNode(hasSetTextAction() and hasText(TITLE)).performScrollTo().performTextReplacement(EDITED)
    }

    private fun checkPrivacyAndPrepare() {
        awaitText("Проверить приватность")
        compose.onNodeWithText("Проверить приватность").performClick()
        val consent = "Я вручную проверил заголовок, текст, теги и регион на личные данные и случайные координаты."
        compose.onNode(isToggleable() and hasAnySibling(hasText(consent))).performScrollTo().performClick()
        compose.onNodeWithText("Подготовить локально").performClick()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun verifyNoRetry(storage: ClaimStorage, writes: Int) {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        assertEquals(writes, storage.writes.get())
    }

    private fun renderEditor(claim: Claim, uncertain: Boolean): ClaimStorage {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ClaimStorage(claim, uncertain)
        val repo = CommunityRepository(storage, CommunityPhotoStore(context))
        compose.setContent {
            var selected by remember { mutableStateOf<String?>(ID) }
            DikoraTheme(darkTheme = false) {
                CommunityScreen(repo, emptyList(), emptyList(), initialDraftId = selected,
                    onInitialDraftConsumed = { selected = null }, onBack = {})
            }
        }
        return storage
    }

    private enum class Claim { AUTOSAVE, READY }

    private class ClaimStorage(private val claim: Claim, private val uncertain: Boolean) : CommunityStorage {
        private val state = AtomicReference(CommunitySnapshot(drafts = listOf(
            CommunityDraft(id = ID, title = TITLE, body = "Синтетический локальный текст",
                createdAt = 10L, updatedAt = 10L)
        )))
        val writes = AtomicInteger()
        val draft get() = state.get().drafts.single()
        override fun load() = CommunityLoadResult.Success(state.get())
        override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
            val before = state.get()
            val candidate = transform(before)
            if (before == candidate) return CommunityWriteResult.Saved(before)
            writes.incrementAndGet()
            if (claim == Claim.READY && candidate.drafts.single().status == CommunityDraftStatus.DRAFT) {
                state.set(candidate)
                return CommunityWriteResult.Saved(candidate)
            }
            if (uncertain) state.set(candidate)
            return CommunityWriteResult.Failure(RESULT, uncertain = uncertain)
        }
    }

    private companion object {
        const val ID = "community-background-claim-fixture"
        const val TITLE = "Исходный черновик"
        const val EDITED = "Изменённый черновик"
        const val RESULT = "Синтетический ответ локального хранилища"
    }
}
