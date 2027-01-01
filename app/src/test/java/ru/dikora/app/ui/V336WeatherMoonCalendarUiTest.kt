package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherUiState
import ru.dikora.app.ui.screens.WeatherHubScreen
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V336WeatherMoonCalendarUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    private fun openMoon() {
        val center = requireNotNull(MetRegionCenters.find("RU-KIR"))
        val now = Instant.parse("2026-12-30T22:30:00Z").toEpochMilli()
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(uiState=WeatherUiState.OfflineWithoutData(center),selectedRegionId=center.regionId,
                    consentGranted=false,nowMs=now,onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("weather-hub-moon-open").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-moon-screen").assertExists()
    }

    @Test fun regionCivilMonthGridSelectsRealDateAndMovesAcrossYear() {
        openMoon()
        compose.onNodeWithTag("weather-moon-calendar-grid").assertExists()
        compose.onNodeWithTag("weather-moon-day-2026-12-31").assertExists()
        compose.onNodeWithTag("weather-moon-day-2026-12-20").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Дата · 2026-12-20").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weather-moon-next-month").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("weather-moon-day-2027-01-15").performScrollTo().performClick()
        compose.onNodeWithText("Дата · 2027-01-15").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Сегодня").performScrollTo().performClick()
        compose.onNodeWithText("Дата · 2026-12-31").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weather-moon-day-2026-12-31").assertExists()
        compose.onNodeWithText("О точности расчёта").performScrollTo().performClick()
        compose.onNodeWithText("Приближённый расчёт",substring=true).performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers="ru-rRU-w320dp-h740dp-mdpi", fontScale=2f)
    fun narrowLargeTextUsesAccessibleCalendarListWithoutLosingDates() {
        openMoon()
        compose.onNodeWithTag("weather-moon-calendar-list").assertExists()
        compose.onNodeWithTag("weather-moon-calendar-grid").assertDoesNotExist()
        compose.onNodeWithTag("weather-moon-day-2026-12-31").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Дата · 2026-12-31").performScrollTo().assertIsDisplayed()
    }
}
