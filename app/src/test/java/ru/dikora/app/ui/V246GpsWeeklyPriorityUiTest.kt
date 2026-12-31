package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.screens.WeatherHubScreen
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V246GpsWeeklyPriorityUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun freshGpsWeekDoesNotInheritStaleRegionAndRegionalFallbackStillHidesFuture() {
        val now = 1798710054975L
        val cell = WeatherGpsCell.fromCoordinates(55.071,38.781)!!
        val pointTime = now + 600000
        val body = """
          {"schemaVersion":3,"targetKind":"GPS_CELL","locationId":"${cell.id}","locationLabel":"Приблизительная геопозиция","timezone":null,
           "latitude":"${cell.latitudeKey}","longitude":"${cell.longitudeKey}","sourceName":"MET Norway Locationforecast 2.0",
           "attribution":"MET Norway / CC BY 4.0 · https://api.met.no/ · https://creativecommons.org/licenses/by/4.0/ · преобразованные данные прогноза",
           "sourceTime":${now - 10000},"receivedAt":${now - 1000},"expiresAt":${now + 3600000},"fetchedAt":${now - 1000},"validUntil":${now + 3600000},"freshness":"CURRENT",
           "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[${cell.longitudeKey},${cell.latitudeKey}]},"properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},"timeseries":[{"time":"${Instant.ofEpochMilli(pointTime)}","data":{"instant":{"details":{"air_temperature":2.0,"wind_speed":3.0}},"next_6_hours":{"details":{"precipitation_amount":1.2}}}}]}}}
        """.trimIndent()
        val gpsForecast = WeatherGpsCellDecoder.decode(cell,body,now).forecast
        val gps = checkNotNull(gpsWeatherPresentation(GpsWeatherResult.Available(cell,gpsForecast,savedOnly=false),cell,false,now))
        assertFalse("Expected genuine fresh GPS fixture",gps.stale)
        val activeGps = mutableStateOf(gps.takeIf { true })
        val center = MetRegionCenters.find("RU-TA")!!
        val stale = WeatherForecast(
            locationId = center.location().id, fetchedAt = now - 7_200_000L,
            validUntil = now - 3_600_000L, sourceName = MET_SOURCE_NAME,
            attribution = MetForecastAdapter.CREDIT,
            hourly = listOf(WeatherForecastPoint(now - 3_600_000L, temperatureC = -5.0),
                WeatherForecastPoint(pointTime, temperatureC = -9.0))
        )
        val expectedDay = Instant.ofEpochMilli(pointTime).atZone(gps.zone.zoneId).toLocalDate()
        val dayTag = "weather-weekly-day-$expectedDay"
        compose.setContent {
            MaterialTheme {
                WeatherHubScreen(uiState = WeatherUiState.StaleOffline(center,stale,"Нет сети."),
                    selectedRegionId = center.regionId, consentGranted = true, nowMs = now,
                    onSelectRegion = {}, onToggleConsent = {}, onRefresh = {}, onBack = {},
                    gatewayConfigured = false, gpsWeather = activeGps.value, gpsConfigured = false)
            }
        }
        compose.onNodeWithTag("weather-hub-tab-weekly").performClick()
        compose.waitForIdle()
        assertTrue("V246_FRESH_GPS_WEEK_WITH_STALE_REGION",
            compose.onAllNodesWithTag(dayTag).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag(dayTag).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { activeGps.value = null }
        compose.onNodeWithTag(dayTag).assertDoesNotExist()
        compose.onNodeWithText("Недельный прогноз недоступен без подтверждённых данных источника.").assertExists()
    }
}
