package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V155ReferenceWeatherUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
    private fun show(dark: Boolean) {
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time = now, temperatureC = -3.5, windSpeedMps = 4.2,
            pressureHpa = 1013.0, humidityPercent = 78, precipitationMm = 0.0004, precipitationNext6hMm = 1.5)
        val forecast = WeatherForecast(locationId = place.id, fetchedAt = now - 60_000L,
            validUntil = now + 3_600_000L, sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT, hourly = listOf(point, point.copy(time = now + 3_600_000L, temperatureC = -2.0, precipitationMm = 0.2), point.copy(time = now + 7_200_000L, temperatureC = -4.0, precipitationMm = 0.1)),
            metCache = MetCacheMetadata(key.first, key.second, null))
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = dark, appearance = AppearanceSettings()) {
                WeatherHubScreen(uiState = WeatherUiState.ValidCache(center, forecast, ForecastSample(point, true)),
                    selectedRegionId = center.regionId, consentGranted = false, nowMs = now,
                    onSelectRegion = { error("Unexpected region change") },
                    onToggleConsent = { error("Unexpected consent") }, onRefresh = { error("Unexpected refresh") },
                    onBack = {}, gatewayConfigured = false)
            }
        }
    }

    @Test @Config(qualifiers = "ru-rRU-w390dp-h844dp-mdpi", fontScale = 1f)
    fun nowHasInlineHourlyPreviewBeforeWeeklyAndMoon() {
        show(false)
        compose.onNodeWithTag("v155-now-hourly-preview").assertExists().performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("v155-now-temp-chart").assertExists()
        compose.onNodeWithTag("v155-now-precip-chart").assertExists()
        val temperature = compose.onNodeWithTag("v155-now-temp-chart").getUnclippedBoundsInRoot()
        val precipitation = compose.onNodeWithTag("v155-now-precip-chart").getUnclippedBoundsInRoot()
        assertTrue("Temperature and precipitation sections must not overlap", temperature.bottom <= precipitation.top)
        compose.onNodeWithTag("v146-open-weekly").assertExists()
        compose.onNodeWithTag("weather-hub-moon-open").assertExists()
        compose.onNodeWithTag("v155-now-hourly-preview").assertExists()
        compose.onNodeWithTag("v146-open-hourly").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hourly-row-0").assertExists()
    }
}
