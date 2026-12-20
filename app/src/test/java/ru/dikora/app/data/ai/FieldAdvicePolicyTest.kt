package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class FieldAdvicePolicyTest {
    @Test fun noIdentificationOrEmergencyAdviceFromModel() {
        for (q in listOf("Можно ли есть эти ягоды?", "Съедобен ли гриб?", "Это ядовито?",
            "Что делать при встрече с медведем?", "Помощь при переохлаждении", "Укусила змея",
            "Безопасно ли выходить на лёд?", "Как остановить кровотечение?")) {
            assertNotNull(q, fieldAdviceLimit(q))
        }
    }

    @Test fun rulesNeedDatedRegionalEvidenceEvenInComparison() {
        for (q in listOf("Можно ловить щуку?", "Разрешена ли охота в мае?", "Норма вылова в Анадыре",
            "Правила рыболовства", "Когда открытие охоты?", "Что запрещено: спиннинг или поплавок?")) {
            assertTrue(q, fieldAdviceLimit(q)?.contains("дат") == true)
        }
    }

    @Test fun directFollowUpDoesNotReopenGeneration() {
        val history = listOf("Можно ловить щуку?")
        assertNotNull(fieldAdviceLimit("А там?", history))
        assertNull(fieldAdviceLimit("Как сменить регион?", history))
    }

    @Test fun ordinaryChatAndRecordsStayAvailable() {
        for (q in listOf("Привет", "Как выбрать регион?", "Покажи мой план безопасности",
            "Сколько рыбалок в журнале?", "Чем поплавок отличается от спиннинга?", "Есть ли у меня палатка?")) {
            assertNull(q, fieldAdviceLimit(q))
        }
    }
}
