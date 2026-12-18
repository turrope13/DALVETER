package ru.dikora.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiActionDismissReceiptTest {
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("synthetic-ai-dismiss", Context.MODE_PRIVATE)
    private val store = SharedPreferencesAiStorage(prefs)
    private val draft = AiActionDraft.Checklist(id = "draft", title = "Список", category = "fixture", items = listOf("Вода"))

    @Test fun failedCommitReportsFailureAndKeepsDraftAvailableForRetry() {
        seed(draft)
        val before = state()
        val refused = SharedPreferencesAiStorage(CommitOverride(prefs, write = false))
        assertTrue(dismissLocalAiActionDraft(refused, "conversation", "message").isFailure)
        assertEquals(before, state())
        assertTrue(dismissLocalAiActionDraft(store, "conversation", "message").isSuccess)
        assertEquals(ActionDraftStatus.DISMISSED, storedStatus())
        assertEquals(1, state().preferences.feedbackProfile.dismissedActionTypes[draft.type])
        assertEquals("Мой вопрос", state().conversations.single().messages.first().text)
    }

    @Test fun visibleButUnconfirmedDismissalStillFailsAndRetryDoesNotCountTwice() {
        seed(draft)
        val uncertain = SharedPreferencesAiStorage(CommitOverride(prefs, write = true))
        val first = dismissLocalAiActionDraft(uncertain, "conversation", "message")
        assertTrue(first.isFailure)
        assertEquals(ActionDraftStatus.DISMISSED, storedStatus())
        assertTrue(dismissLocalAiActionDraft(store, "conversation", "message").isSuccess)
        assertEquals(1, state().preferences.feedbackProfile.dismissedActionTypes[draft.type])
    }

    @Test fun repeatedDismissalDoesNotChangeFeedbackAndAppliedDraftIsPreserved() {
        seed(draft)
        assertTrue(dismissLocalAiActionDraft(store, "conversation", "message").isSuccess)
        val after = state()
        assertTrue(dismissLocalAiActionDraft(store, "conversation", "message").isSuccess)
        assertEquals(after, state())
        seed(draft.copy(status = ActionDraftStatus.APPLIED))
        val applied = state()
        assertTrue(dismissLocalAiActionDraft(store, "conversation", "message").isFailure)
        assertEquals(applied, state())
    }

    private fun seed(value: AiActionDraft) {
        val conversation = AiConversation(id = "conversation", title = "Локальный диалог", createdAt = 100L, updatedAt = 102L,
            messages = listOf(
                AiMessage(id = "question", role = AiMessageRole.USER, text = "Мой вопрос", createdAt = 100L),
                AiMessage(id = "message", role = AiMessageRole.ASSISTANT, text = "Черновик", createdAt = 101L, actionDraft = value)
            ))
        assertTrue(store.update { AiSnapshot(conversations = listOf(conversation)) } is AiWriteResult.Saved)
    }

    private fun state() = (store.load() as AiLoadResult.Success).snapshot
    private fun storedStatus() = state().conversations.single().messages.last().actionDraft?.status

    private class CommitOverride(private val prefs: SharedPreferences, private val write: Boolean) : SharedPreferences by prefs {
        override fun edit(): SharedPreferences.Editor {
            val editor = prefs.edit()
            return object : SharedPreferences.Editor by editor {
                override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                    editor.putString(key, value)
                    return this
                }
                override fun commit(): Boolean {
                    if (write) check(editor.commit())
                    return false
                }
            }
        }
    }
}
