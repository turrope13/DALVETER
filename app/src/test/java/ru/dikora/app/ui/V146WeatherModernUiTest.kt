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
class V146WeatherModernUiTest {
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
            attribution = MetForecastAdapter.CREDIT, hourly = listOf(point),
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
    fun currentWeatherUsesEqualMetricCellsAndActualSourceValues() {
        show(false)
        assertTrue("V146_DETAIL_MUST_HAVE_METRIC_GRID", compose.onAllNodesWithTag("v146-detail-metric-wind").fetchSemanticsNodes().size == 1)
        val wind = compose.onNodeWithTag("v146-detail-metric-wind")
        val pressure = compose.onNodeWithTag("v146-detail-metric-pressure")
        wind.performScrollTo().assertIsDisplayed()
        pressure.performScrollTo().assertIsDisplayed()
        val w = wind.getUnclippedBoundsInRoot()
        val p = pressure.getUnclippedBoundsInRoot()
        assertEquals((w.right - w.left).value, (p.right - p.left).value, 1f)
        compose.onNodeWithText("Ветер: 4,2 м/с").assertExists()
        compose.onNodeWithText("Давление на уровне моря: 1013 гПа").assertExists()
        compose.onNodeWithText("Осадки за 1 ч: < 0,001 мм").assertExists()
        compose.onNodeWithText("Осадки за следующие 6 ч: 1,5 мм").assertExists()
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-state-banner").assertExists()
        compose.onNodeWithTag("weather-forecast-warning").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ощущается:", substring = true).assertDoesNotExist()
    }

    @Test @Config(qualifiers = "ru-rRU-w320dp-h640dp-mdpi", fontScale = 2f)
    fun compactCurrentWeatherStackKeepsKnownMetricsAndDetailTabs() {
        val cfg = compose.activity.resources.configuration
        assertEquals(320, cfg.screenWidthDp)
        assertEquals(2f, cfg.fontScale, 0.001f)
        show(true)
        assertTrue("V146_DETAIL_MUST_HAVE_COMPACT_STACK", compose.onAllNodesWithTag("v146-detail-metrics-stack").fetchSemanticsNodes().size == 1)
        compose.onNodeWithTag("v146-detail-metric-wind").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("v146-detail-metric-pressure").performScrollTo().assertIsDisplayed()
        for (tab in listOf("now", "hourly", "weekly", "places", "diary")) {
            compose.onNodeWithTag("weather-hub-tab-$tab").assertExists().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithTag("weather-forecast-warning").assertTextContains("Штормовые предупреждения этим источником не передаются.")
    }
}
