package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCloudConsentTransitionTest {
    @Test
    fun samePromptIsRejectedAgainAfterConsentIsRevoked() {
        val prompt = "  Как сверить список снаряжения?  "
        val localContext = "ТЕСТОВЫЙ ЛОКАЛЬНЫЙ КОНТЕКСТ — не для передачи"

        fun prepare(consent: Boolean) =
            AiPrivacyGate.sanitizeForCloud(prompt, localContext, consent)

        assertTrue(prepare(false).isFailure)
        val prepared = prepare(true).getOrThrow()
        assertEquals("Как сверить список снаряжения?", prepared.first)
        assertTrue(prepared.second.isEmpty())
        assertTrue(prepare(false).isFailure)
    }

    @Test
    fun consentCannotPrepareBlankPromptOrSubstituteLocalContext() {
        val prepared = AiPrivacyGate.sanitizeForCloud(
            prompt = "   ",
            knowledgeContext = "ТЕСТОВЫЙ НЕПУСТОЙ ЛОКАЛЬНЫЙ КОНТЕКСТ",
            isCloudConsentGranted = true
        )
        assertTrue(prepared.isFailure)
    }
}
