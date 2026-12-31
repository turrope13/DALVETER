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
class V191ReferenceTypographyUiTest {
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
    @Test fun homeSingleStatusPillLeavesSourceDisclosureBelowWeatherMetrics() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                ReleaseV2HomeScreen(onOpenWeather={},weatherUiState=state(),weatherRegionId="RU-TA",weatherNowMs=now)
            }
        }
        val value = compose.onNodeWithTag("release-v2-weather-status").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        val receipt = compose.onNodeWithTag("release-v2-weather-receipt")
        assertTrue("V191_HOME_RECEIPT_ABOVE_VALUE", receipt.getUnclippedBoundsInRoot().bottom <= value.top)
        receipt.assertIsDisplayed().assertTextContains("Получено",substring=true)
        compose.onNodeWithTag("release-v2-weather-metrics").assertExists()
    }

    @Test fun detailedWeatherUsesCompactPillAndStillShowsCredit() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
        val hero=compose.onNodeWithTag("v146-detail-current-panel").getUnclippedBoundsInRoot()
        val pill=compose.onNodeWithTag("weather-state-banner").getUnclippedBoundsInRoot()
        assertTrue("V191_WEATHER_STATUS_PILL_WIDTH", (pill.right-pill.left).value <= (hero.right-hero.left).value*0.78f)
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-state-banner").assertExists()
        compose.onNodeWithTag("weather-forecast-warning").performScrollTo().assertIsDisplayed()
    }
}
