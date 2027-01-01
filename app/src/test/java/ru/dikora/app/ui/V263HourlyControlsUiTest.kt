package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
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
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.time.Instant

/**
 * Synthetic cache fixture; actual phone-width layout and accessible control semantics.
 * Horizontal scrolling remains available for the long time series, not the metric controls.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-notnight-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V263HourlyControlsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun hourlyControlsFitPhoneWidthAndEveryMetricIsReachable() {
        val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val points = (0..72).map { hour -> WeatherForecastPoint(
            time = now + hour*3_600_000L, temperatureC = 1.0 + hour/10.0,
            pressureHpa = 1013.0 + hour/10.0, humidityPercent = 40,
            windSpeedMps = 3.0, windGustMps = 5.0, cloudCoverPercent = 60,
            precipitationMm = 0.0,
        ) }
        val forecast = WeatherForecast(
            locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=points, metCache=MetCacheMetadata(key.first,key.second,null),
        )
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=WeatherUiState.ValidCache(center,forecast,ForecastSample(points.first(),true)),
                    selectedRegionId=center.regionId, consentGranted=false, nowMs=now,
                    onSelectRegion={},onToggleConsent={},onRefresh={},onBack={})
            }
        }
        compose.onNodeWithTag("weather-hub-tab-hourly").performClick()
        assertTrue("V263_HOURLY_METRIC_SELECTOR",
            compose.onAllNodesWithTag("weather-hourly-metric-selector").fetchSemanticsNodes().size == 1)
        val selector=compose.onNodeWithTag("weather-hourly-metric-selector")
        selector.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()
        val bounds=listOf(24,48,72).map { hours ->
            compose.onNodeWithTag("weather-hourly-period-$hours")
                .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()
                .getUnclippedBoundsInRoot()
        }
        val widths=bounds.map { (it.right-it.left).value }
        assertTrue("equal period button widths", widths.max()-widths.min() <= 2f)
        assertTrue("period controls within phone viewport", bounds.first().left>=0.dp && bounds.last().right<=390.dp)
        selector.performClick()
        listOf("temperature","pressure","humidity","wind","gust","cloud").forEach { metric ->
            compose.onNodeWithTag("weather-hourly-metric-$metric").assertExists().assertHasClickAction()
        }
        compose.onNodeWithTag("weather-hourly-metric-pressure").performClick()
        compose.onNodeWithTag("weather-temp-chart-label").assertTextContains("Давление на уровне моря, гПа")
        selector.assertTextContains("Давление на уровне моря, гПа").performClick()
        compose.onNodeWithTag("weather-hourly-metric-humidity").performClick()
        compose.onNodeWithTag("weather-temp-chart-label").assertTextContains("Влажность, %")
    }
}
