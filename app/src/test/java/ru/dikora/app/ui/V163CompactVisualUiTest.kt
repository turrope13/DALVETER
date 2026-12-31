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
class V163CompactVisualUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val now = Instant.parse("2026-12-29T12:00:00Z").toEpochMilli()
    private fun state(): WeatherUiState.ValidCache {
        val center = MetRegionCenters.find("RU-TA")!!
        val place = center.location()
        val key = requireNotNull(place.metCoordinates())
        val point = WeatherForecastPoint(time=now, temperatureC=-9.2, windSpeedMps=3.7, windDirectionDegrees=159,
            pressureHpa=1032.1, humidityPercent=86, cloudCoverPercent=100, precipitationMm=0.0, precipitationNext6hMm=0.0)
        val forecast = WeatherForecast(locationId=place.id, fetchedAt=now-60_000L, validUntil=now+3_600_000L,
            sourceName=MET_SOURCE_NAME, attribution=MetForecastAdapter.CREDIT,
            hourly=listOf(point,point.copy(time=now+3_600_000L)),metCache=MetCacheMetadata(key.first,key.second,null))
        return WeatherUiState.ValidCache(center,forecast,ForecastSample(point,true))
    }
    private fun verifyDisclosure(tag:String) {
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertTextContains(MetForecastAdapter.CREDIT,substring=true)
            .assertHasClickAction().performClick()
        compose.onNodeWithTag("v163-source-full-details").assertTextContains(MetForecastAdapter.CREDIT,substring=true)
        compose.onNodeWithTag("v163-source-open-provider").assertHasClickAction()
        compose.onNodeWithTag("v163-source-open-license").assertHasClickAction()
        compose.onNodeWithTag("v163-source-dismiss").performClick()
        compose.onNodeWithTag("v163-source-full-details").assertDoesNotExist()
    }
    @Test fun homeCompactCreditRemainsAccessible() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                ReleaseV2HomeScreen(onOpenWeather={},weatherUiState=state(),weatherRegionId="RU-TA",weatherNowMs=now)
            }
        }
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("-9,2 °C")
        verifyDisclosure("release-v2-weather-source")
        val b=compose.onNodeWithTag("v104-editorial-weather-hero").getUnclippedBoundsInRoot()
        assertTrue("V163_HOME_HERO_COMPACT height=${(b.bottom-b.top).value}",(b.bottom-b.top)<=350.dp)
        compose.onNodeWithText("Новости и изменения").assertIsDisplayed()
    }
    @Test fun detailedForecastShowsDataBeforeFullCredit() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
        val panel=compose.onNodeWithTag("v146-detail-current-panel")
        panel.assertIsDisplayed()
        verifyDisclosure("weather-forecast-credit")
    }
}
