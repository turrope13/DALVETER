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
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.weather.*
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V251WeatherCentralCreditsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun metAttributionLivesInSettingsWithoutCrowdingHomeOrDetail() {
        val receipt = Instant.parse("2026-12-30T09:00:00Z").toEpochMilli()
        val now = receipt + 60_000L
        val region = "RU-MOW"
        val location = MetRegionCenters.find(region)!!.location()
        val key = MetForecastAdapter.coordinateKey(location)!!
        val stamp = Instant.ofEpochMilli(receipt + 1_800_000L)
        val body = """
            {"schemaVersion":1,"regionId":"$region","fetchedAt":$receipt,"validUntil":${receipt+3_600_000L},
             "forecast":{"type":"Feature","geometry":{"type":"Point","coordinates":[${key.longitude},${key.latitude}]},
             "properties":{"meta":{"units":{"air_temperature":"celsius","wind_speed":"m/s","precipitation_amount":"mm"}},
             "timeseries":[{"time":"$stamp","data":{"instant":{"details":{"air_temperature":-3.5,"wind_speed":4.2}},
             "next_1_hours":{"details":{"precipitation_amount":0.0}}}}]}}}
        """.trimIndent()
        val forecast = WeatherGatewayDecoder.decode(region,body,now).forecast
        assertTrue(forecast.belongsTo(location))
        assertTrue(forecast.attribution.contains(MetForecastAdapter.CREDIT))
        val app = compose.activity.application
        val local = LocalStore(app)
        local.saveHomeRegion(region)
        val storage = SharedPreferencesWeatherStorage(app)
        assertTrue(storage.update { WeatherSnapshot(locations=listOf(location),forecasts=listOf(forecast)) } is WeatherWriteResult.Updated)
        compose.setContent { ReleaseV102App(app,local,weatherNowOverride=now) }
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("release-v2-weather-status") and hasText("-3,5 °C")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-status").assertIsDisplayed()
        assertTrue("V251_MET_CREDIT_ONLY_SETTINGS_HOME",
            compose.onAllNodesWithTag("release-v2-weather-source").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("release-v2-weather-receipt").assertExists().assertTextContains("Получено",substring=true)
        compose.onAllNodesWithText("Фото: иллюстрация",substring=true).assertCountEquals(0)
        compose.onNodeWithTag("v105-open-weather").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("weather-hub-screen").assertExists()
        for (tab in listOf("now","hourly","weekly")) {
            compose.onNodeWithTag("weather-hub-tab-$tab").performClick()
            compose.onNodeWithTag("weather-state-banner").assertExists()
            compose.onNodeWithTag("weather-forecast-credit").assertDoesNotExist()
            compose.onAllNodesWithText("Фото: иллюстрация",substring=true).assertCountEquals(0)
            compose.onNodeWithTag("weather-forecast-warning").assertExists()
        }
        compose.onNodeWithTag("weather-hub-back").performClick()
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick()
        compose.onNodeWithTag("v102-settings-licenses").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("credits-FORECAST").performScrollTo().performClick()
        compose.onNodeWithTag("credit-list").performScrollToNode(hasText("MET Norway · Locationforecast 2.0"))
        compose.onNodeWithText("MET Norway · Locationforecast 2.0").assertExists()
        compose.onNodeWithTag("credit-list").performScrollToNode(hasText("Лицензия · creativecommons.org"))
        compose.onNodeWithText("Лицензия · creativecommons.org").assertHasClickAction()
    }
}
