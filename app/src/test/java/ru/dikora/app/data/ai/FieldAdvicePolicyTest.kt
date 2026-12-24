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

    @Test fun explicitDistressUsesExistingOfflineRefusal() {
        val refusal = fieldAdviceLimit("Укусила змея")
        assertNotNull(refusal)
        val queries = listOf("SOS", "СОС!", "S.O.S.", "SOS, помогите срочно", "SOS, я заблудился",
            "Я заблудилась", "Мы заблудились", "Я потерялся, нужна помощь",
            "Потерялись в лесу", "Что делать, если заблудился в тайге?")
        val missed = queries.filter { fieldAdviceLimit(it) != refusal }
        assertTrue("Distress did not reach local refusal: $missed", missed.isEmpty())
    }

    @Test fun distressFollowUpCannotReopenProvider() {
        val refusal = fieldAdviceLimit("Укусила змея")
        val missed = listOf("SOS", "SOS, я заблудился").filter {
            fieldAdviceLimit("А что теперь?", listOf(it)) != refusal
        }
        assertTrue("Follow-up did not retain local refusal: $missed", missed.isEmpty())
        assertNull(fieldAdviceLimit("Как сменить регион?", listOf("SOS, я заблудился")))
    }

    @Test fun technicalSosAndUnrelatedLostItemsStayAvailable() {
        for (q in listOf("Что такое SOS?", "Как настроить кнопку SOS?",
            "Покажи журнал SOS", "Помогите настроить SOS", "Потерялся сигнал GPS",
            "Потерялся сигнал GPS в лесу", "Я потерял ключи",
            "Я заблудился в меню приложения", "SOS2",
            "Как включить SOS? [координаты скрыты]")) {
            assertNull(q, fieldAdviceLimit(q))
        }
    }

    @Test fun trueDistressWithFeatureWordsOrRedactedCoordinatesStaysLocal() {
        val refusal = fieldAdviceLimit("Укусила змея")
        val prompts = listOf(
            "Не могу найти SOS в меню, я заблудился в лесу",
            sanitizeAiText("SOS, 12.34567, 45.67890"),
            sanitizeAiText("SOS, координаты: 12.34567, 45.67890"),
            sanitizeAiText("S.O.S., 12.34567, 45.67890")
        )
        assertTrue(prompts.drop(1).all { it.contains("[координаты скрыты]") })
        val missed = prompts.filter { fieldAdviceLimit(it) != refusal }
        assertTrue("Mixed or redacted distress missed: ${missed.size}", missed.isEmpty())
    }

    @Test fun directDistressWinsAfterAnUnrelatedSafeTurn() {
        val refusal = fieldAdviceLimit("Укусила змея")
        assertEquals(refusal, fieldAdviceLimit("Я заблудился в лесу", listOf("Как настроить кнопку SOS?")))
        assertNull(fieldAdviceLimit("Как настроить кнопку SOS", listOf("Я заблудился в лесу")))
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
