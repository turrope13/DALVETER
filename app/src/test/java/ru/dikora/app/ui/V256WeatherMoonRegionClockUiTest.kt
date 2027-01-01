package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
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
class V256WeatherMoonRegionClockUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun moonDefaultsToSelectedRegionClockAndAllowsManualZone() {
        val center = MetRegionCenters.find("RU-PRI")!!
        // UTC still December 30; the selected Vladivostok region is already December 31.
        val now = Instant.parse("2026-12-30T16:30:00Z").toEpochMilli()
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(uiState=WeatherUiState.OfflineWithoutData(center),selectedRegionId=center.regionId,
                    consentGranted=false,nowMs=now,onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("weather-hub-moon-open").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("weather-hub-moon-screen").assertIsDisplayed()
        assertTrue("V256_MOON_SELECTED_REGION_ZONE",
            compose.onAllNodesWithText("Часовой пояс · Владивосток").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithText("Дата · 2026-12-31").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Часовой пояс · Владивосток").performScrollTo().performClick()
        compose.onNodeWithText("Время UTC").performClick()
        compose.onNodeWithText("Дата · 2026-12-30").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Часовой пояс · Время UTC").assertExists()
        compose.onNodeWithText("Фаза Луны:",substring=true).performScrollTo().assertIsDisplayed()
    }

    @Test fun moonUsesResolvedRegionZoneMissingFromStandaloneDefaults() {
        val center = MetRegionCenters.find("RU-KIR")!!
        val now = Instant.parse("2026-12-30T22:30:00Z").toEpochMilli()
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(uiState=WeatherUiState.OfflineWithoutData(center),selectedRegionId=center.regionId,
                    consentGranted=false,nowMs=now,onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("weather-hub-moon-open").performScrollTo().performClick()
        compose.onNodeWithText("Часовой пояс · Киров").assertExists()
        compose.onNodeWithText("Дата · 2026-12-31").performScrollTo().assertIsDisplayed()
    }
}
