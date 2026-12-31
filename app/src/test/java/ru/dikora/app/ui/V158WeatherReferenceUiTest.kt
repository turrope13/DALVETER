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
class V158WeatherReferenceUiTest {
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
    fun brandedWeatherShowsFiveReachableTabsAndEqualThreeMetricCells() {
        show(false)
        compose.onNodeWithTag("v103-brand-masthead").assertIsDisplayed()
        for (tab in listOf("now", "hourly", "weekly", "places", "diary")) {
            compose.onNodeWithTag("weather-hub-tab-$tab").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("v158-current-weather-photo", useUnmergedTree = true).assertExists()
        val wind = compose.onNodeWithTag("v146-detail-metric-wind")
        val precipitation = compose.onNodeWithTag("v146-detail-metric-precip1")
        val pressure = compose.onNodeWithTag("v146-detail-metric-pressure")
        wind.performScrollTo().assertIsDisplayed()
        val a = wind.getUnclippedBoundsInRoot()
        val b = precipitation.getUnclippedBoundsInRoot()
        val c = pressure.getUnclippedBoundsInRoot()
        assertEquals((a.right - a.left).value, (b.right - b.left).value, 1f)
        assertEquals((a.right - a.left).value, (c.right - c.left).value, 1f)
        assertTrue(a.right <= b.left && b.right <= c.left)
        compose.onNodeWithTag("v158-weather-region-selector").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("weather-hub-tab-places").assertIsSelected()
    }
}
