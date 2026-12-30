package ru.dikora.app.ui

import android.app.Application
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.ForecastSample
import ru.dikora.app.data.weather.MET_SOURCE_NAME
import ru.dikora.app.data.weather.MetCacheMetadata
import ru.dikora.app.data.weather.MetForecastAdapter
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastPoint
import ru.dikora.app.data.weather.WeatherUiState
import ru.dikora.app.data.weather.compactInstant
import ru.dikora.app.data.weather.metCoordinates
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/**
 * Geometry of the hourly charts. Font scale and width come from the Android configuration,
 * not from a LocalDensity override.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherHubChartLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h1000dp-notnight-mdpi", fontScale = 1f)
    fun wideDaylightChartsStackWithoutOverlap() = assertWideCharts(expectNight = false)

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h1000dp-night-mdpi", fontScale = 1f)
    fun wideNightChartsStackWithoutOverlap() = assertWideCharts(expectNight = true)

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h640dp-notnight-mdpi", fontScale = 2f)
    fun narrowWidthAnd200PercentFontUseConfigurationTable() = assertTableMode(expectedWidthDp = 320)

    @Test
    @Config(qualifiers = "ru-rRU-w600dp-h1000dp-notnight-mdpi", fontScale = 2f)
    fun wideWidthAt200PercentFontStillUsesConfigurationTable() = assertTableMode(expectedWidthDp = 600)

    private fun assertWideCharts(expectNight: Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(600, config.screenWidthDp)
        assertEquals(1f, config.fontScale, 0.01f)
        val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        assertEquals(if (expectNight) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO, night)
        showHourly()
        compose.onNodeWithTag("weather-now-warning").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weather-now-source").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Давление 1013 гПа", substring = true).assertExists()
        compose.onNodeWithTag("weather-hub-tab-hourly").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hourly-chart-stack").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weather-temp-chart-label").assertIsDisplayed()
        compose.onNodeWithText("Осадки за 1 ч, мм").assertIsDisplayed()
        compose.onNodeWithTag("weather-hourly-accessible-table").assertDoesNotExist()

        val temp = compose.onNodeWithTag("weather-temp-chart").getUnclippedBoundsInRoot()
        val precip = compose.onNodeWithTag("weather-precip-chart").getUnclippedBoundsInRoot()
        val tempHeight = temp.bottom - temp.top
        val precipHeight = precip.bottom - precip.top
        val tempWidth = temp.right - temp.left
        assertTrue("temperature height $tempHeight", tempHeight >= 124.dp)
        assertTrue("precipitation height $precipHeight", precipHeight >= 72.dp)
        assertTrue("charts overlap: temp.bottom=${temp.bottom} precip.top=${precip.top}", precip.top - temp.bottom >= 8.dp)
        assertEquals(temp.left.value, precip.left.value, 1f)
        assertEquals(temp.right.value, precip.right.value, 1f)
        assertTrue("width $tempWidth", tempWidth >= 400.dp)
        compose.onNode(hasContentDescription("График температуры от -2 до 3 градусов, 3 точек, пропуски не соединяются", substring = true)).assertExists()
        compose.onNode(hasContentDescription("максимум 0,2 мм", substring = true)).assertExists()
        compose.onNode(hasContentDescription("след меньше 0,001 мм, это не ноль", substring = true)).assertExists()
        compose.onNode(hasContentDescription("отмеренный ноль", substring = true)).assertExists()
        compose.onNode(hasContentDescription("Пропуски не заполняются", substring = true)).assertExists()
        compose.onNode(hasContentDescription("0,1 мм", substring = true)).assertDoesNotExist()
    }

    private fun assertTableMode(expectedWidthDp: Int) {
        val config = compose.activity.resources.configuration
        assertEquals(expectedWidthDp, config.screenWidthDp)
        assertEquals(2f, config.fontScale, 0.01f)
        showHourly()
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        compose.onNodeWithTag("weather-hourly-accessible-table").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("weather-temp-chart").assertDoesNotExist()
        compose.onNodeWithTag("weather-precip-chart").assertDoesNotExist()
        compose.onNodeWithTag("weather-hourly-chart-stack").assertDoesNotExist()
    }

    private fun showHourly() {
        val now = compactInstant("2026-12-29T12:00:00Z")
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val points = listOf(
            WeatherForecastPoint(time = now, temperatureC = -2.0, precipitationMm = 0.0, pressureHpa = 1013.0),
            WeatherForecastPoint(time = now + 3_600_000L, humidityPercent = 40),
            WeatherForecastPoint(time = now + 7_200_000L, temperatureC = 1.0, precipitationMm = 0.0004),
            WeatherForecastPoint(time = now + 10_800_000L, temperatureC = 3.0, precipitationMm = 0.2),
        )
        val forecast = WeatherForecast(
            locationId = place.id,
            fetchedAt = now - 60_000L,
            validUntil = now + 3_600_000L,
            sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = points,
            metCache = MetCacheMetadata(key.first, key.second, null),
        )
        compose.setContent {
            DikoraAppearanceTheme(darkTheme = isSystemInDarkTheme(), appearance = AppearanceSettings()) {
                WeatherHubScreen(
                    uiState = WeatherUiState.FreshOnline(center, forecast, ForecastSample(points.first(), true)),
                    selectedRegionId = "RU-TA",
                    consentGranted = true,
                    nowMs = now,
                    onSelectRegion = {},
                    onToggleConsent = {},
                    onRefresh = {},
                    onBack = {},
                )
            }
        }
    }
}
