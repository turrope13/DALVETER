package ru.dikora.app.data.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReservedPilotCommandTest {
    @Test fun reservedFirstTokenIsRecognizedEvenWithoutValidGrant() {
        val reserved = listOf(
            "/онлайн", "/ОНЛАЙН", "  /ОнЛаЙн согласен вопрос",
            "\t/онлайн\tвопрос", "\n/онлайн\nвопрос",
            "/pc", "/PC", "  /pC legacy", "\t/pc\t"
        )
        reserved.forEach { assertTrue(isReservedAiPilotCommand(it)) }
        println("AI_PILOT_RESERVED_BOUNDARY_OK reserved=${reserved.size}")
    }

    @Test fun ordinaryTextAndLongerTokensAreNotReservedCommands() {
        val ordinary = listOf(
            "", "  ", "Обычный вопрос", "Что значит /онлайн?",
            "Команда /pc отключена?", "/онлайновый", "/онлайн-согласен",
            "/онлайн: вопрос", "/pc-check", "/pc2", "/pc/legacy",
            "x /онлайн согласен", "онлайн", "pc"
        )
        ordinary.forEach { assertFalse(isReservedAiPilotCommand(it)) }
        println("AI_PILOT_RESERVED_BOUNDARY_OK ordinary=${ordinary.size}")
    }
}
