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
class V169ReferenceDensityUiTest {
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
            hourly=(0..3).map { point.copy(time=now+it*3_600_000L) },metCache=MetCacheMetadata(key.first,key.second,null))
        return WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true))
    }
    @Test fun homeHeroAndThreeNewsRowsFitReferenceViewport() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                ReleaseV2HomeScreen(onOpenWeather={},weatherUiState=state(),weatherRegionId="RU-TA",weatherNowMs=now,newsRegionId="RU-TA")
            }
        }
        val hero=compose.onNodeWithTag("v104-editorial-weather-hero").getUnclippedBoundsInRoot()
        assertTrue("V169_HOME_DENSITY heroHeight=${(hero.bottom-hero.top).value}",hero.bottom-hero.top<=280.dp)
        val third=compose.onNodeWithTag("v145-news-row-hunt-legal-education").getUnclippedBoundsInRoot()
        assertTrue("V169_HOME_THREE_NEWS thirdBottom=${third.bottom.value}",third.bottom<=735.dp)
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertIsDisplayed().assertTextContains("Получено",substring=true)
        compose.onNodeWithTag("release-v2-news-hunt-legal-education-source").assertHasClickAction().assertHeightIsAtLeast(48.dp)
    }
    @Test fun detailShowsCompactCurrentAndHourlyPreviewWithoutFirstScroll() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
        val panel=compose.onNodeWithTag("v146-detail-current-panel").getUnclippedBoundsInRoot()
        assertTrue("V169_DETAIL_DENSITY heroHeight=${(panel.bottom-panel.top).value}",panel.bottom-panel.top<=275.dp)
        val preview=compose.onNodeWithTag("v155-now-hourly-preview").getUnclippedBoundsInRoot()
        assertTrue("V169_DETAIL_HOURLY firstPlotTop=${preview.top.value}",preview.top<=630.dp)
        compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
        compose.onNodeWithTag("weather-state-banner").assertExists()
        compose.onNodeWithTag("weather-forecast-warning").performScrollTo().assertIsDisplayed()
    }
}
