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
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V182ReferenceViewportUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
    private fun state(): WeatherUiState.ValidCache {
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time=now, temperatureC=-9.2, windSpeedMps=3.7, windDirectionDegrees=159,
            pressureHpa=1032.1, humidityPercent=86, cloudCoverPercent=100, precipitationMm=0.0, precipitationNext6hMm=0.0, feelsLikeC=-12.0, windGustMps=7.0)
        val forecast = WeatherForecast(locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=(0..3).map { i -> point.copy(time=now+i*3_600_000L, temperatureC=-9.2+i, cloudCoverPercent=if(i==3) null else 100, windSpeedMps=if(i==3) 2.0 else 3.7) },metCache=MetCacheMetadata(key.first,key.second,null))
        return WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true))
    }
    @Test fun completeWeatherOverviewFitsTheFirstViewport() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
        val preview=compose.onNodeWithTag("v155-now-hourly-preview").getUnclippedBoundsInRoot()
        assertTrue("V182_FIRST_GRAPH_TOP actual=${preview.top.value}",preview.top<=500.dp)
        val week=compose.onNodeWithTag("v146-open-weekly")
        val moon=compose.onNodeWithTag("weather-hub-moon-open")
        assertTrue("V182_FIRST_MOON_BOTTOM actual=${moon.getUnclippedBoundsInRoot().bottom.value}",moon.getUnclippedBoundsInRoot().bottom<=810.dp)
        week.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        moon.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-state-banner").assertExists()
        compose.onNodeWithTag("weather-forecast-warning").performScrollTo().assertIsDisplayed()
    }
}
