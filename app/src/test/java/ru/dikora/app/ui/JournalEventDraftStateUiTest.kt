package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.ui.screens.rememberJournalEventEditorSelection
import ru.dikora.app.ui.screens.rememberJournalEventTextDraft

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalEventDraftStateUiTest {
    @get:Rule val compose = createComposeRule()

    private val original = JournalEventEntity(id = "old-event", outingId = "outing-a", type = JournalEventType.NOTE,
        title = "Старая заметка", comment = "Сохранённое", occurredAt = 10)
    private val owner = mutableStateOf("outing-a")
    private val currentRow = mutableStateOf(original)
    private val queue = RejectingLocalQueue()
    private val restoration = StateRestorationTester(compose)

    @Test fun failedWriteThenRecreationPreservesCreateDraftAndExplicitCancelDiscardsIt() {
        show()
        compose.onNodeWithText("Новый").performClick()
        compose.onNodeWithTag("comment").performTextReplacement("Несохранённая заметка")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Локальная запись отклонена").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("comment").assertTextEquals("Несохранённая заметка")
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithTag("comment").assertDoesNotExist()
        compose.onNodeWithText("Новый").performClick()
        compose.onNodeWithTag("comment").assertTextEquals("")
        compose.runOnIdle { assertEquals(1, queue.attempts) }
    }

    @Test fun editingKeepsOriginalBaselineAcrossRecreationAndNeverCarriesDraftToAnotherOuting() {
        show()
        compose.onNodeWithText("Редактировать").performClick()
        compose.onNodeWithTag("comment").performTextReplacement("Правка А")
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle { currentRow.value = original.copy(comment = "Изменено в другом окне") }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("comment").assertTextEquals("Правка А")
        compose.runOnIdle { assertEquals(1, queue.attempts) }
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle {
            assertEquals(original, queue.expected)
            assertEquals("Правка А", queue.comment)
            owner.value = "outing-b"
        }
        compose.onNodeWithTag("comment").assertDoesNotExist()
        compose.onNodeWithText("Новый").performClick()
        compose.onNodeWithTag("comment").assertTextEquals("")
    }

    private fun show() {
        restoration.setContent {
            val editor = rememberJournalEventEditorSelection(owner.value)
            val editing = editor.editingEvent.value
            Column {
                TextButton(onClick = { editor.creatingEvent.value = true }) { BasicText("Новый") }
                TextButton(onClick = { editor.editingEvent.value = currentRow.value }) { BasicText("Редактировать") }
                if (editor.creatingEvent.value || editing != null) {
                    val draft = rememberJournalEventTextDraft(editing)
                    BasicTextField(draft.comment.value, { draft.comment.value = it }, Modifier.testTag("comment"))
                    TextButton(onClick = { queue.submit(editing, draft.comment.value) }) { BasicText("Сохранить") }
                    TextButton(onClick = { editor.creatingEvent.value = false; editor.editingEvent.value = null }) { BasicText("Отмена") }
                    queue.failure.value?.let { BasicText(it) }
                }
            }
        }
    }

    private class RejectingLocalQueue {
        var attempts = 0
        var expected: JournalEventEntity? = null
        var comment: String? = null
        val failure = mutableStateOf<String?>(null)
        fun submit(original: JournalEventEntity?, draft: String) {
            attempts++
            expected = original
            comment = draft
            failure.value = "Локальная запись отклонена"
        }
    }
}
