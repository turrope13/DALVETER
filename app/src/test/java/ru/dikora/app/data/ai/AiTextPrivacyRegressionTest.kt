package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiTextPrivacyRegressionTest {
    @Test fun ordinaryRussianWordsPreserved() {
        val text = "Исключение из правил. Ключевой фактор. Токенизация текста."
        assertEquals(text, sanitizeAiText(text))
    }

    @Test fun explicitSecretsRedacted() {
        assertEquals("пароль: [скрыто]", sanitizeAiText("пароль: exampleSecret"))
        assertEquals("token: [скрыто]", sanitizeAiText("token=exampleSecret"))
        assertEquals("api key: [скрыто]", sanitizeAiText("api key: exampleSecret"))
    }

    @Test fun unlabelledSeparatorStillProtected() {
        assertEquals("пароль: [скрыто]", sanitizeAiText("пароль exampleSecret"))
    }

    @Test fun redactionIsIdempotent() {
        val once = sanitizeAiText("пароль: exampleSecret")
        assertEquals(once, sanitizeAiText(once))
    }

    @Test fun contactsAndCoordinatesRemainProtected() {
        val raw = "test@example.com; +372 5555 1234; 59.12345, 24.12345"
        val safe = sanitizeAiText(raw)
        assertFalse(safe.contains("test@example.com"))
        assertFalse(safe.contains("5555 1234"))
        assertFalse(safe.contains("59.12345"))
    }

    @Test fun longPromptIsTruncatedAfterRedaction() {
        val raw = "пароль: exampleSecret " + "слово ".repeat(400)
        val safe = sanitizeAiText(raw)
        assertEquals(1500, safe.length)
        assertFalse(safe.contains("exampleSecret"))
        assertEquals("[скрыто]", sanitizeAiText("пароль: exampleSecret").takeLast(8))
    }

    private fun assertUtf8RoundTrip(text: String) {
        val encoded = Charsets.UTF_8.newEncoder().encode(java.nio.CharBuffer.wrap(text))
        assertEquals(text, Charsets.UTF_8.newDecoder().decode(encoded).toString())
    }

    @Test fun historyMessageCapCannotPersistHalfOfSupplementaryCharacter() {
        val ordinary = "а".repeat(1_499)
        val safe = sanitizeAiText(ordinary + "\uD83C\uDF32")
        assertFalse("a message must not end with an orphan high surrogate", safe.last().isHighSurrogate())
        assertEquals(ordinary, safe)
        assertUtf8RoundTrip(safe)
        assertEquals(safe, sanitizeAiText(safe))
    }

    @Test fun allPersistedTextCapsRetainCompleteSupplementaryCharacters() {
        val symbol = "\uD83C\uDF32"
        for (limit in listOf(72, 100, 120, 240, 500, 1_500)) {
            val prefix = "а".repeat(limit - 2)
            val fits = prefix + symbol
            assertEquals(fits, sanitizeAiText(fits, limit))
            assertUtf8RoundTrip(fits)
            val nextPrefix = prefix + "а"
            val cut = sanitizeAiText(nextPrefix + symbol, limit)
            assertFalse("cap $limit must not cut a supplementary character", cut.last().isHighSurrogate())
            assertEquals(nextPrefix, cut)
            assertUtf8RoundTrip(cut)
        }
    }

    @Test fun previouslyTruncatedQuestionTitleSurvivesStrictReopenEncoding() {
        // Mirrors the existing 72-unit conversation-title projection before storage sanitizes it.
        val ordinary = "а".repeat(71)
        val title = (ordinary + "\uD83C\uDF32").take(72)
        val saved = sanitizeAiText(title, 100)
        assertFalse("pre-truncated title must not retain an orphan high surrogate", saved.last().isHighSurrogate())
        assertEquals(ordinary, saved)
        assertUtf8RoundTrip(saved)
    }

    @Test fun unicodeCapStillAppliesAfterRedactionAndHandlesTinyLimits() {
        val symbol = "\uD83C\uDF32"
        val raw = "token=synthetic-fixture " + "а".repeat(100)
        val redacted = sanitizeAiText(raw)
        assertFalse(redacted.contains("synthetic-fixture"))
        val cap = redacted.length + 1
        val safe = sanitizeAiText(raw + symbol, cap)
        assertEquals(redacted, safe)
        assertUtf8RoundTrip(safe)
        assertEquals("", sanitizeAiText(symbol, 0))
        assertEquals("", sanitizeAiText(symbol, 1))
        assertEquals(symbol, sanitizeAiText(symbol, 2))
    }
}
