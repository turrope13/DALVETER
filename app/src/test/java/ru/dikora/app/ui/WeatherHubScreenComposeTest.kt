package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHubScreenComposeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun staleStateNeverClaimsCurrentWeatherAndSwitchesTabsAt200PercentFont() {
        val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val center = MetRegionCenters.find("RU-TA")!!
        val staleForecast = WeatherForecast(
            locationId = center.location().id,
            fetchedAt = now - 7_200_000L,
            validUntil = now - 3_600_000L,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(now - 3_600_000L, temperatureC = -5.0, windSpeedMps = 3.0)),
        )
        var pickedRegion: String? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2.0f)) {
                MaterialTheme {
                    WeatherHubScreen(
                        uiState = WeatherUiState.StaleOffline(center, staleForecast, "Нет сети."),
                        selectedRegionId = "RU-TA",
                        consentGranted = true,
                        nowMs = now,
                        onSelectRegion = { pickedRegion = it },
                        onToggleConsent = {},
                        onRefresh = {},
                        onBack = {},
                    )
                }
            }
        }
        for (tab in listOf("now", "hourly", "weekly", "places", "diary")) {
            compose.onNodeWithTag("weather-hub-tab-$tab").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("weather-now-caption").assertTextContains("не текущая погода", substring = true)
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithTag("weather-hourly-accessible-table").assertIsDisplayed()
        compose.onNodeWithTag("weather-hub-tab-places").assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithTag("weather-region-search").performScrollTo().assertIsDisplayed().performTextInput("Владивосток")
        compose.onNodeWithTag("weather-region-RU-PRI").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("RU-PRI", pickedRegion) }
    }
}
