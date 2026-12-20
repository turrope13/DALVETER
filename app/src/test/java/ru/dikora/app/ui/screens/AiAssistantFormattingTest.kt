package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class AiAssistantFormattingTest {
    @Test fun onlyAuthoritativeLocalModelReceiptsAreLabelledQwen() {
        assertEquals(true, isQwenAnswerEvidence("Локальная модель. Передано записей: 2. Они не подтверждают все выводы модели."))
        assertEquals(true, isQwenAnswerEvidence("Ответ локальной нейросети Qwen2.5 с контекстом Core 3.0."))
        assertEquals(false, isQwenAnswerEvidence("Qwen недоступна, ответ подготовлен другим способом."))
        assertEquals(false, isQwenAnswerEvidence("Найден справочный материал про Qwen."))
        assertEquals(false, isQwenAnswerEvidence("Ответ облачной модели (OpenRouter BYOK)."))
    }

    @Test fun headingsAndBold() {
        assertEquals("Заголовок\nВажно: текст", formatAssistantText("## Заголовок\n**Важно:** текст").text)
    }

    @Test fun bulletLists() {
        assertEquals("• Удочка\n  • Приманка", formatAssistantText("- Удочка\n  * Приманка").text)
    }

    @Test fun plainTextPreserved() {
        val raw = "Температура: -5 °C\n\n[скрыто]"
        assertEquals(raw, formatAssistantText(raw).text)
    }

    @Test fun unmatchedMarkersPreserved() {
        assertEquals("Текст **без пары", formatAssistantText("Текст **без пары").text)
    }

    @Test fun emptyText() {
        assertEquals("", formatAssistantText("").text)
    }
}
