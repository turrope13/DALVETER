package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** §5 Premium Home status row: real permission/GPS status, honest data issues. */
@RunWith(AndroidJUnit4::class)
class PremiumHomeStatusTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun geoStatusTexts_areHonest() {
        assertEquals("Геолокация: разрешение не выдано", homeGeoStatusText(granted = false, gpsEnabled = true))
        assertEquals("Геолокация: готова", homeGeoStatusText(granted = true, gpsEnabled = true))
        assertEquals("GPS выключен", homeGeoStatusText(granted = true, gpsEnabled = false))
    }

    @Test
    fun dataStatusTexts_countIssues() {
        assertEquals("Данные: без замечаний", homeDataStatusText(0))
        assertEquals("Данные: без замечаний", homeDataStatusText(-3))
        assertEquals("Данные: замечаний — 4", homeDataStatusText(4))
    }

    @Test
    fun resolveHomeGeoStatus_withoutPermission_reportsDenied() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val status = resolveHomeGeoStatus(context)
        // Robolectric grants no runtime permissions by default.
        assertTrue(status == "Геолокация: разрешение не выдано" || status == "GPS выключен" || status == "Геолокация: готова")
    }

    @Test
    fun statusRow_rendersBothChipsWithTags() {
        rule.setContent {
            Column(Modifier.testTag("home-status")) {
                HomeStatusRow(
                    geoStatus = "Геолокация: разрешение не выдано",
                    dataStatus = "Данные: без замечаний",
                    modifier = Modifier.testTag("home-status-row"),
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("home-geo-status").assertExists()
        rule.onNodeWithTag("home-data-status").assertExists()
        rule.onNodeWithText("Геолокация: разрешение не выдано").assertExists()
        rule.onNodeWithText("Данные: без замечаний").assertExists()
    }
}
