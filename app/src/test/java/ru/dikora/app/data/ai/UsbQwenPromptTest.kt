package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsbQwenPromptTest {
    @Test fun separatesCodeFromHistoryText() {
        assertEquals("12345678" to "Как устроен компас?", parseUsbPrompt(" /PC 12345678 Как устроен компас? "))
    }

    @Test fun rejectsMalformedRequests() {
        listOf("/pc", "/pc 12345678", "/pc 1234567 test", "/pc 123456789 test",
            "/pc 12345678 a\nb", "/pc 12345678 " + "x".repeat(801), "ordinary question"
        ).forEach { assertNull(parseUsbPrompt(it)) }
    }

    @Test fun acceptsUpperBound() {
        val question = "a".repeat(800)
        assertEquals(question, parseUsbPrompt("/pc 12345678 $question")?.second)
    }
}
