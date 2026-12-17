package ru.dikora.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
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
import ru.dikora.app.ui.screens.CommunityEditorAutosave
import ru.dikora.app.ui.screens.rememberCommunityEditorInput
import ru.dikora.app.ui.screens.rememberCommunityEditorSession

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityTextEditorRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    private val old = CommunityDraft(id = "fixture-local", title = "Личный текст", body = "На устройстве",
        happenedAt = 10L, createdAt = 20L, updatedAt = 30L, tags = listOf("карта"), outingId = "fixture-trip")
    private val newRow = old.copy(body = "Новый подтверждённый текст", updatedAt = 31L)
    private val storage = FixtureStorage()
    private val repository = CommunityRepository(storage, CommunityPhotoStore(ApplicationProvider.getApplicationContext<Context>()))
    private var automatic = 0
    private var attempts = 0
    private var last: CommunityWriteResult? = null

    @Test fun afterRejectedWriteRestorationKeepsTextButDoesNotResubmitAndCannotOverwriteNewer() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val editor = rememberCommunityEditorSession { true }
            val initial = editor.draft.value
            Column {
                TextButton(onClick = {
                    val loaded = storage.row
                    editor.open.value = true
                    editor.draft.value = loaded
                    editor.baseline.value = CommunityEditorDraftBaseline(loaded.id, loaded)
                    editor.recoveringText = false
                }) { BasicText("Открыть") }
                if (editor.open.value && initial != null) {
                    val input = rememberCommunityEditorInput(initial.id, initial.body)
                    val content = initial.copy(body = input.value)
                    CommunityEditorAutosave(content, content != initial, editor.recoveringText, onPending = {}) {
                        automatic++
                        last = repository.saveEditorDraft(it, editor.baseline.value?.committed)
                    }
                    BasicTextField(input.value, { input.value = it }, Modifier.testTag("community-text"))
                    TextButton(onClick = {
                        attempts++
                        last = repository.saveEditorDraft(content, editor.baseline.value?.committed)
                    }) { BasicText("Сохранить") }
                    TextButton(onClick = {
                        editor.open.value = false
                        editor.draft.value = null
                        editor.baseline.value = null
                    }) { BasicText("Отмена") }
                }
            }
        }
        compose.onNodeWithText("Открыть").performClick()
        compose.onNodeWithTag("community-text").performTextReplacement("Несохранённая правка")
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertTrue(last is CommunityWriteResult.Failure)
            assertEquals(old, storage.row)
            assertEquals(1, attempts)
            storage.reject = false
            storage.row = newRow
        }
        val autoBefore = compose.runOnIdle { automatic }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("community-text").assertTextEquals("Несохранённая правка")
        compose.mainClock.advanceTimeBy(900)
        compose.runOnIdle {
            assertEquals(autoBefore, automatic)
            assertEquals(1, attempts)
            assertEquals(newRow, storage.row)
        }
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertTrue(last is CommunityWriteResult.Failure)
            assertEquals(newRow, storage.row)
            assertEquals(2, attempts)
        }
        compose.onNodeWithTag("community-text").performTextReplacement("Новая ручная правка")
        compose.mainClock.advanceTimeBy(900)
        compose.waitUntil(timeoutMillis = 5_000L) { automatic > autoBefore }
        compose.runOnIdle {
            assertEquals(autoBefore + 1, automatic)
            assertEquals(newRow, storage.row)
        }
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithTag("community-text").assertDoesNotExist()
        compose.onNodeWithText("Открыть").performClick()
        compose.onNodeWithTag("community-text").assertTextEquals(newRow.body)
    }

    @Test fun editorWithInFlightOrCommittedMediaDoesNotRestoreAnIncompleteTextSession() {
        val restoration = StateRestorationTester(compose)
        val allowed = androidx.compose.runtime.mutableStateOf(false)
        val baselineWithMedia = old.copy(photoFileNames = listOf("synthetic-private-filename.jpg"))
        val source = androidx.compose.runtime.mutableStateOf(old)
        restoration.setContent {
            val editor = rememberCommunityEditorSession { allowed.value }
            Column {
                TextButton(onClick = {
                    editor.open.value = true
                    editor.draft.value = source.value
                    editor.baseline.value = CommunityEditorDraftBaseline(source.value.id, source.value)
                }) { BasicText("Открыть") }
                if (editor.open.value) {
                    val draft = checkNotNull(editor.draft.value)
                    val input = rememberCommunityEditorInput(draft.id, draft.body)
                    BasicTextField(input.value, { input.value = it }, Modifier.testTag("media-bound-text"))
                    BasicText("Редактор открыт")
                }
            }
        }
        compose.onNodeWithText("Открыть").performClick()
        compose.onNodeWithText("Редактор открыт").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Редактор открыт").assertDoesNotExist()
        compose.runOnIdle { allowed.value = true; source.value = baselineWithMedia }
        compose.onNodeWithText("Открыть").performClick()
        compose.onNodeWithText("Редактор открыт").assertExists()
        compose.onNodeWithTag("media-bound-text").performTextReplacement("Текст другого владельца")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Редактор открыт").assertDoesNotExist()
        compose.runOnIdle { source.value = newRow.copy(id = "unrelated-owner") }
        compose.onNodeWithText("Открыть").performClick()
        compose.onNodeWithTag("media-bound-text").assertTextEquals(newRow.body)
        compose.runOnIdle { assertEquals(0, attempts); assertEquals(0, automatic) }
    }

    private inner class FixtureStorage : CommunityStorage {
        var row = old
        var reject = true
        override fun load() = CommunityLoadResult.Success(CommunitySnapshot(drafts = listOf(row)))
        override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
            if (reject) return CommunityWriteResult.Failure("Синтетический отказ")
            return try {
                val changed = transform(CommunitySnapshot(drafts = listOf(row)))
                row = changed.drafts.single()
                CommunityWriteResult.Saved(changed)
            } catch (error: IllegalArgumentException) {
                CommunityWriteResult.Failure(error.message.orEmpty())
            }
        }
    }
}
