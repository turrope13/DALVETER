package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.ai.AiMode
import ru.dikora.app.data.ai.AiProviderMode

/** Exact shared preflight used by both visual styles; no repository/provider/network invocation. */
class AiComposerRouteTest {
    @Test fun explicitOptionalProvidersRemainExplicitForAllModes() {
        for (provider in listOf(AiProviderMode.ONLY_LOCAL,AiProviderMode.ONLY_CLOUD,AiProviderMode.DISABLED)) {
            for (mode in AiMode.entries) {
                assertEquals(AiComposerRoute.EXPLICIT_PROVIDER,selectAiComposerRoute(provider,mode,"Тестовый вопрос",true))
                assertEquals(AiComposerRoute.EXPLICIT_PROVIDER,selectAiComposerRoute(provider,mode,"а".repeat(501),false))
            }
        }
    }

    @Test fun defaultAutoLocalEligibleOnly() {
        val ordinary="Тестовый нейтральный вопрос"
        assertEquals(AiComposerRoute.PC_SESSION,selectAiComposerRoute(AiProviderMode.AUTO,AiMode.LOCAL,ordinary,true))
        assertEquals(AiComposerRoute.PC_SESSION,selectAiComposerRoute(AiProviderMode.AUTO,AiMode.LOCAL,"а".repeat(500),true))
        assertEquals(AiComposerRoute.OFFLINE,selectAiComposerRoute(null,AiMode.LOCAL,ordinary,true))
        assertEquals(AiComposerRoute.OFFLINE,selectAiComposerRoute(AiProviderMode.AUTO,AiMode.LOCAL,ordinary,false))
    }

    @Test fun structuredModesStayOfflineWithoutPcDisclosure() {
        for (mode in AiMode.entries.filter{it!=AiMode.LOCAL}) {
            assertEquals(AiComposerRoute.OFFLINE,selectAiComposerRoute(AiProviderMode.AUTO,mode,"Тестовый вопрос",true))
        }
    }

    @Test fun rawOversizeControlAndReservedCommandsStayOffline() {
        for (raw in listOf("а".repeat(501)," "+"а".repeat(500),"а".repeat(500)+" ","строка\nвторая","тест\u0000","/pc тест","/онлайн тест"," ")) {
            assertEquals(AiComposerRoute.OFFLINE,selectAiComposerRoute(AiProviderMode.AUTO,AiMode.LOCAL,raw,true))
        }
    }
}
