package ru.dikora.app.data.ai

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiConfirmedDeleteTest {
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("synthetic-ai-delete", Context.MODE_PRIVATE)
    private val storage = SharedPreferencesAiStorage(prefs)
    private val target = AiConversation(id = "target", title = "Локальный диалог", createdAt = 100L, updatedAt = 101L,
        messages = listOf(AiMessage(id = "question", role = AiMessageRole.USER, text = "Старый вопрос", createdAt = 100L)))
    private val other = AiConversation(id = "other", title = "Другой диалог", createdAt = 90L, updatedAt = 90L)

    @Test fun staleConfirmationPreservesEditedMessageEvenWithSameTimestamp() {
        val opened = seed(target).conversations.first()
        val newer = target.copy(messages = listOf(target.messages.single().copy(text = "Исправленный вопрос")))
        val before = seed(newer)
        assertTrue(deleteConfirmedLocalAiConversation(storage, opened) is AiWriteResult.Failure)
        assertEquals(before, state())
        assertTrue(deleteConfirmedLocalAiConversation(storage, before.conversations.first()) is AiWriteResult.Saved)
        assertEquals(listOf(other), state().conversations)
    }

    @Test fun exactTargetDeletesOnlyThatConversation() {
        val before = seed(target)
        assertTrue(deleteConfirmedLocalAiConversation(storage, before.conversations.first()) is AiWriteResult.Saved)
        assertEquals(before.copy(conversations = listOf(other)), state())
    }

    @Test fun alreadyRemovedTargetDoesNotDeleteAnotherConversation() {
        val before = seed(other, includeOther = false)
        assertTrue(deleteConfirmedLocalAiConversation(storage, target) is AiWriteResult.Failure)
        assertEquals(before, state())
    }

    private fun seed(row: AiConversation, includeOther: Boolean = true): AiSnapshot {
        assertTrue(storage.update { it.copy(conversations = if (includeOther) listOf(row, other) else listOf(row)) } is AiWriteResult.Saved)
        return state()
    }

    private fun state() = (storage.load() as AiLoadResult.Success).snapshot
}
