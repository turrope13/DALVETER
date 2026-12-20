package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelHistoryPrivacyTest {
    @Test
    fun promptKeepsOnlyPostResetUserTurnsWhenOnePrivateModuleIsRevoked() {
        val preResetMarker = "СИНИЙ-КЕДР"
        val privateMarker = "ФИОЛЕТОВЫЙ-КЕДР"
        val preResetUser = "Прежний вопрос: контрольная метка $preResetMarker"
        val postResetUser = "Как просушить палатку после дождя?"
        val currentUser = "Можно ли затем убрать её в чехол?"
        val privateAssistant = "Личная запись журнала: контрольная метка $privateMarker."
        val original = AiConversation(
            createdAt = 10L,
            context = AiLaunchContext(module = AiModule.JOURNAL, recordId = "synthetic-entry"),
            messages = listOf(AiMessage(role = AiMessageRole.USER, text = preResetUser, createdAt = 10L)),
        )
        val full = AiPreferences(
            usePersonalData = true,
            enabledModules = AiModule.entries.filterNot { it == AiModule.KNOWLEDGE }.toSet(),
        )
        val limited = full.copy(enabledModules = full.enabledModules - AiModule.JOURNAL)
        val before = AiSnapshot(conversations = listOf(original), preferences = full)
        val reset = conversationsAfterPermissionChange(before, limited, now = 100L).single()
        assertEquals(100L, requireNotNull(reset.contextResetAt))
        assertEquals(original.messages, reset.messages)

        val conversation = reset.copy(
            messages = reset.messages + listOf(
                // A user turn stamped at the reset boundary is still eligible.
                AiMessage(role = AiMessageRole.USER, text = postResetUser, createdAt = 100L),
                // The only citation is still allowed, but it does not account for the private prose.
                AiMessage(
                    role = AiMessageRole.ASSISTANT,
                    text = privateAssistant,
                    createdAt = 101L,
                    sources = listOf(AiSource(AiModule.GEAR, "synthetic-gear", "Палатка")),
                ),
            ),
        )

        fun format(preferences: AiPreferences): String =
            QwenTokenizer.buildMultiTurnChatPrompt(
                history = modelHistory(conversation, preferences).map {
                    QwenChatTurn(if (it.role == AiMessageRole.USER) "user" else "assistant", it.text)
                },
                currentUserPrompt = currentUser,
            )

        // With identical post-reset history and full permission, the canary reaches the formatter.
        assertTrue("Full access should admit the post-reset assistant canary", privateMarker in format(full))
        val prompt = format(limited)
        val priorTurn = "<|im_start|>user\n$postResetUser\n<|im_end|>"
        val currentTurn = "<|im_start|>user\n$currentUser\n<|im_end|>"
        assertTrue(priorTurn in prompt)
        assertTrue(currentTurn in prompt)
        assertTrue(prompt.indexOf(priorTurn) < prompt.indexOf(currentTurn))
        assertFalse("The pre-reset question must not enter the model prompt", preResetMarker in prompt)
        assertFalse("A remaining GEAR citation cannot authorize the assistant prose", privateMarker in prompt)
    }
}
