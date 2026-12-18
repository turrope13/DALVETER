package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.search.GlobalSearchLoad
import ru.dikora.app.data.search.GlobalSearchModule

class GlobalSearchEmptyPresentationTest {
    @Test fun partialFailureInAllModulesAcknowledgesReadableSources() {
        val load = GlobalSearchLoad(emptyList(), mapOf(GlobalSearchModule.WEATHER to "read failed"), emptyMap(), emptySet())
        assertEquals("В прочитанных данных совпадений нет", globalSearchEmptyMessage(load, GlobalSearchModule.ALL).title)
    }

    @Test fun selectedUnavailableModuleStillSaysItCouldNotBeRead() {
        val load = GlobalSearchLoad(emptyList(), mapOf(GlobalSearchModule.WEATHER to "read failed"), emptyMap(), emptySet())
        assertEquals("Модуль недоступен", globalSearchEmptyMessage(load, GlobalSearchModule.WEATHER).title)
        assertEquals("Совпадений нет", globalSearchEmptyMessage(load, GlobalSearchModule.KNOWLEDGE).title)
    }

    @Test fun totalFailureAndPartialWarningRemainDistinct() {
        val failures = GlobalSearchModule.entries.filter { it != GlobalSearchModule.ALL }.associateWith { "read failed" }
        val unavailable = GlobalSearchLoad(emptyList(), failures, emptyMap(), emptySet())
        assertEquals("Источники недоступны", globalSearchEmptyMessage(unavailable, GlobalSearchModule.ALL).title)

        val warning = GlobalSearchLoad(emptyList(), emptyMap(), mapOf(GlobalSearchModule.MAP to "partial data"), emptySet())
        assertEquals("В прочитанных данных совпадений нет", globalSearchEmptyMessage(warning, GlobalSearchModule.ALL).title)
    }
}
