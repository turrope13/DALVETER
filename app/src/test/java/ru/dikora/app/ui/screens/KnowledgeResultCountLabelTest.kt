package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class KnowledgeResultCountLabelTest {
    @Test
    fun russianResultCountUsesCorrectNounForSixteenRepresentativeCounts() {
        val expected = listOf(
            0 to "0 материалов",
            1 to "1 материал",
            2 to "2 материала",
            4 to "4 материала",
            5 to "5 материалов",
            11 to "11 материалов",
            12 to "12 материалов",
            14 to "14 материалов",
            21 to "21 материал",
            22 to "22 материала",
            25 to "25 материалов",
            71 to "71 материал",
            99 to "99 материалов",
            101 to "101 материал",
            111 to "111 материалов",
            999 to "999 материалов"
        )
        expected.forEach { (count, label) ->
            assertEquals("Russian result count: $count", label, knowledgeResultCountLabel(count))
        }
        println("R59_RESULT_COUNT_UNIT_OK cases=${expected.size}")
    }
}
