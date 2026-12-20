package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.ai.AiPreferences

class AiModelDownloadAdmissionTest {
    @Test fun downloadProgressRendersLiteralPercentAtStartAndDuringTransfer() {
        assertEquals(
            "Загрузка: 0% (0.0 / 468.6 МБ) · подключение...",
            formatAiModelDownloadProgress(0, 0f, "подключение..."),
        )
        assertEquals(
            "Загрузка: 57% (267.1 / 468.6 МБ) · 1.50 МБ/с",
            formatAiModelDownloadProgress(57, 267.1f, "1.50 МБ/с"),
        )
        assertTrue(formatAiModelDownloadProgress(100, 468.6f, "2.00 МБ/с").startsWith("Загрузка: 100%"))
    }

    @Test fun defaultWifiOnlyUnknownNeverStartsFakeDownloadOrChangesPolicy() {
        val settings = AiPreferences()
        assertTrue(settings.downloadOverWifiOnly)
        val received = mutableListOf<Pair<Boolean, Boolean>>()
        val messages = mutableListOf<String>()
        dispatchAiModelDownload(settings.downloadOverWifiOnly, null, { messages.add(it) }) { wifi, cell ->
            received.add(wifi to cell)
        }
        assertTrue(received.isEmpty())
        assertEquals(listOf(AI_MODEL_WIFI_NOT_CONFIRMED), messages)
        assertTrue(settings.downloadOverWifiOnly)
    }

    @Test fun knownUnsuitableNetworkAlsoNeverDispatchesWifiOnly() {
        var blocked = false
        dispatchAiModelDownload(true, false, { blocked = true }) { _, _ -> fail("unexpected dispatch") }
        assertTrue(blocked)
    }

    @Test fun checkedWifiRemainsEligibleWithoutCellularFlag() {
        val entries = mutableListOf<Pair<Boolean, Boolean>>()
        dispatchAiModelDownload(true, true, { fail("checked Wi-Fi was denied") }) { wifi, cell ->
            entries.add(wifi to cell)
        }
        assertEquals(listOf(true to false), entries)
    }

    @Test fun existingExplicitSwitchOffCanStillAllowCellularButNotClaimWifi() {
        val explicitOptIn = AiPreferences().copy(downloadOverWifiOnly = false)
        val entries = mutableListOf<Pair<Boolean, Boolean>>()
        dispatchAiModelDownload(explicitOptIn.downloadOverWifiOnly, null, { fail("existing opt-in was changed") }) { wifi, cell ->
            entries.add(wifi to cell)
        }
        assertEquals(listOf(false to true), entries)
    }

    @Test fun wifiMustBeValidatedWithInternetAndWithoutVpn() {
        assertTrue(isValidatedModelWifi(true, true, true, false))
        assertFalse(isValidatedModelWifi(false, true, true, false))
        assertFalse(isValidatedModelWifi(true, false, true, false))
        assertFalse(isValidatedModelWifi(true, true, false, false))
        assertFalse(isValidatedModelWifi(true, true, true, true))
    }
}
