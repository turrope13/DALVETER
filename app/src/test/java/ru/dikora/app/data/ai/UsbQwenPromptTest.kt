package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineQwenPromptTest {
    @Test fun explicitRequestOnly() {
        assertEquals("Как устроен компас?", parseOnlineQuestion("/онлайн согласен Как устроен компас?"))
        listOf("Обычный вопрос", "/онлайн", "/онлайн вопрос", "/pc 12345678 test",
            "/онлайн согласен a\nb", "/онлайн согласен " + "x".repeat(801)
        ).forEach { assertNull(parseOnlineQuestion(it)) }
    }

    @Test fun exactFreeHostOnly() {
        val domain = "example-test-0000.a.tuna.free"
        assertEquals("https://$domain/v1/ask", dalveterAskUrl(domain))
        listOf("", "127.0.0.1", "http://$domain", "$domain:80", "$domain.invalid",
            "$domain/api", "$domain@localhost", "a.tuna.free").forEach { assertNull(dalveterAskUrl(it)) }
    }
}
