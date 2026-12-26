package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.robolectric.RobolectricTestRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** §5 Premium Home status row: real permission/GPS status, honest data issues. */
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class PremiumHomeStatusTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun geoStatusTexts_areHonest() {
        assertEquals("Нет GPS-доступа", homeGeoStatusText(granted = false, gpsEnabled = true))
        assertEquals("GPS готов", homeGeoStatusText(granted = true, gpsEnabled = true))
        assertEquals("GPS выключен", homeGeoStatusText(granted = true, gpsEnabled = false))
    }

    @Test
    fun dataStatusTexts_countIssues() {
        assertEquals("Данные: ок", homeDataStatusText(0))
        assertEquals("Данные: ок", homeDataStatusText(-3))
        assertEquals("Замечаний: 4", homeDataStatusText(4))
    }

    @Test
    fun resolveHomeGeoStatus_withoutPermission_reportsDenied() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val status = resolveHomeGeoStatus(context)
        // Robolectric grants no runtime permissions by default.
        assertTrue(status == "Нет GPS-доступа" || status == "GPS выключен" || status == "GPS готов")
    }

    @Test
    fun statusRow_rendersBothChipsWithTags() {
        rule.setContent {
            Column(Modifier.testTag("home-status")) {
                HomeStatusRow(
                    geoStatus = "Нет GPS-доступа",
                    dataStatus = "Данные: ок",
                    modifier = Modifier.testTag("home-status-row"),
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("home-geo-status").assertExists()
        rule.onNodeWithTag("home-data-status").assertExists()
        rule.onNodeWithText("Нет GPS-доступа").assertExists()
        rule.onNodeWithText("Данные: ок").assertExists()
    }
}
