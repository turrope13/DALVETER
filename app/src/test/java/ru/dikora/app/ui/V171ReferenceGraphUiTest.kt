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
class V171ReferenceGraphUiTest {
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
    @Test fun confirmedHourlyConditionsAndCompactGraphMatchReference() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings()) {
                WeatherHubScreen(uiState=state(),selectedRegionId="RU-TA",consentGranted=false,nowMs=now,
                    onSelectRegion={error("Unexpected region")},onToggleConsent={error("Unexpected consent")},onRefresh={},onBack={})
            }
        }
        for (i in 0..2) assertEquals("V171_CONFIRMED_HOURLY_ICON $i",1,
            compose.onAllNodesWithTag("v171-hourly-condition-$i",useUnmergedTree=true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("v171-hourly-condition-3",useUnmergedTree=true).assertDoesNotExist()
        val preview=compose.onNodeWithTag("v155-now-hourly-preview").getUnclippedBoundsInRoot()
        assertTrue("V171_PREVIEW_DENSITY height=${(preview.bottom-preview.top).value}",preview.bottom-preview.top<=235.dp)
        val temp=compose.onNodeWithTag("v155-now-temp-chart").getUnclippedBoundsInRoot()
        val precip=compose.onNodeWithTag("v155-now-precip-chart").getUnclippedBoundsInRoot()
        assertTrue("Temperature/precipitation must not overlap",temp.bottom<=precip.top)
        compose.onNodeWithTag("v155-now-precip-chart-max").assertTextEquals("Максимум по точкам: 0 мм")
        compose.onNodeWithTag("v146-open-weekly").assertExists()
        compose.onNodeWithTag("weather-hub-moon-open").assertExists()
    }
}
