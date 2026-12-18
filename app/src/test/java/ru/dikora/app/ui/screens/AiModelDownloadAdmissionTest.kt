package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.ai.AiPreferences

class AiModelDownloadAdmissionTest {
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
}
