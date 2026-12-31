package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableLongStateOf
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
@Config(
    sdk = [34], fontScale = 2.0f,
    qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", application = Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV102HomeWeatherShellUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val receipt = Instant.parse("2026-12-30T09:00:00Z").toEpochMilli()
    private val expiry = receipt + 3_600_000L
    private val now = receipt + 60_000L
    private val time = mutableLongStateOf(now)
    private val app get() = compose.activity.application

    // No HTTP or GPS. A local fixture is decoded through the real gateway
    // envelope adapter, which generates the required region-bound MET metadata.
    private fun decoded(region: String, temperature: Double, futureOnly: Boolean = false): Pair<WeatherLocation, WeatherForecast> {
        val location = MetRegionCenters.find(region)!!.location()
        val key = MetForecastAdapter.coordinateKey(location)!!
        val stamp = Instant.ofEpochMilli(receipt + if (futureOnly) 7_200_000L else 1_800_000L)
        val body = """
            {
              "schemaVersion": 1,
              "regionId": "$region",
              "fetchedAt": $receipt,
              "validUntil": $expiry,
              "forecast": {
                "type": "Feature",
                "geometry": {"type": "Point", "coordinates": [${key.longitude}, ${key.latitude}]},
                "properties": {
                  "meta": {"units": {
                    "air_temperature": "celsius", "wind_speed": "m/s", "wind_from_direction": "degrees",
                    "air_pressure_at_sea_level": "hPa", "precipitation_amount": "mm"
                  }},
                  "timeseries": [{
                    "time": "$stamp",
                    "data": {
                      "instant": {"details": {"air_temperature": $temperature, "wind_speed": 4.2,
                        "wind_from_direction": 270, "air_pressure_at_sea_level": 1014.0}},
                      "next_1_hours": {"details": {"precipitation_amount": 0.0004}},
                      "next_6_hours": {"details": {"precipitation_amount": 1.5}}
                    }
                  }]
                }
              }
            }
        """.trimIndent()
        val forecast = WeatherGatewayDecoder.decode(region, body, now).forecast
        assertNotNull(forecast.metCache)
        assertTrue(forecast.belongsTo(location))
        return location to forecast
    }

    private fun open(region: String, vararg fixtures: Pair<WeatherLocation, WeatherForecast>, dark: Boolean = false) {
        val cfg = compose.activity.resources.configuration
        assertEquals(320, cfg.screenWidthDp)
        assertEquals(2.0f, cfg.fontScale, 0.001f)
        val local = LocalStore(app)
        local.saveHomeRegion(region)
        local.saveDarkTheme(dark)
        val storage = SharedPreferencesWeatherStorage(app)
        assertTrue(storage.update {
            WeatherSnapshot(locations = fixtures.map { it.first }, forecasts = fixtures.map { it.second })
        } is WeatherWriteResult.Updated)
        // Verify the exact real storage read before exercising the root UI.
        val stored = storage.load() as WeatherLoadResult.Success
        assertEquals(fixtures.map { it.second }.toSet(), stored.forecasts.toSet())
        compose.setContent {
            ReleaseV102App(app, local, weatherNowOverride = time.longValue)
        }
    }

    private fun waitStatus(expected: String) {
        // A visible loading marker distinguishes the unchanged source label
        // from the completed local read, so empty-state tests cannot false-pass.
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("release-v2-weather-loading").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodes(hasTestTag("release-v2-weather-status") and hasText(expected))
                    .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("release-v2-weather-status")
            .performScrollTo().assertIsDisplayed().assertTextEquals(expected)
    }

    private fun noForecastFields() {
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
    }

    @Test fun emptyCacheCompletesActualLocalReadAndOpensHub() {
        open("RU-MOW")
        waitStatus("Пока нет данных")
        noForecastFields()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()
        compose.onNodeWithTag("weather-hub-screen").assertExists()
    }

    @Test fun validDecodedCacheShowsSourceTraceAndIndependentFieldsInActualShell() {
        open("RU-MOW", decoded("RU-MOW", -3.5), dark = true)
        waitStatus("-3,5 °C")
        compose.onNodeWithTag("release-v2-weather-region").assertTextContains("Москва", substring = true)
        compose.onNodeWithTag("release-v2-weather-metrics").performScrollTo().assertIsDisplayed()
            .assertTextContains("откуда 270°", substring = true)
            .assertTextContains("на уровне моря 1014 гПа", substring = true)
            .assertTextContains("следующий 1 ч: < 0,001 мм", substring = true)
            .assertTextContains("следующие 6 ч: 1,5 мм", substring = true)
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        val received = WeatherRegionTimezones.formatFull(receipt,WeatherRegionTimezones.resolve("RU-MOW"))
        compose.onNodeWithTag("release-v2-weather-receipt").performScrollTo().assertIsDisplayed()
            .assertTextContains("Получено $received", substring = true)
        compose.onNodeWithText("Ближайший расчёт прогноза (не датчик)").assertExists()
        compose.onNodeWithText("Штормовые предупреждения этим источником не передаются.").assertExists()
    }

    @Test fun actualMountedHomeReclassifiesAtExpiryAndHidesFutureReceiptThenRecovers() {
        open("RU-MOW", decoded("RU-MOW", -3.5))
        waitStatus("-3,5 °C")
        compose.runOnIdle { time.longValue = expiry }
        waitStatus("-3,5 °C · не текущая погода")
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertExists().assertTextContains("Получено",substring=true)
        compose.runOnIdle { time.longValue = receipt - 1L }
        waitStatus("Время или содержимое сохранённого прогноза не подтверждено.")
        noForecastFields()
        compose.runOnIdle { time.longValue = now }
        waitStatus("-3,5 °C")
    }

    @Test fun staleFutureOnlyCacheKeepsCreditButDoesNotDisplayFutureSampleAsHistorical() {
        time.longValue = expiry
        open("RU-MOW", decoded("RU-MOW", -3.5, futureOnly = true))
        waitStatus("Сохранённые данные устарели · не текущая погода")
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertExists().assertTextContains("Получено",substring=true)
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        compose.onNodeWithText("-3,5 °C", substring = true).assertDoesNotExist()
    }

    @Test fun actualPickerChangesRegionWithoutShowingCachedForeignValues() {
        open("RU-MOW", decoded("RU-PRI", 12.0))
        waitStatus("Пока нет данных")
        noForecastFields()
        compose.onNodeWithTag("v105-open-weather").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-tab-places").assertIsDisplayed().performClick()
        compose.onNodeWithTag("weather-region-search").performScrollTo().performTextInput("Владивосток")
        compose.onNodeWithTag("weather-region-RU-PRI").performScrollTo().performClick()
        compose.onNodeWithTag("weather-hub-back").performClick()
        waitStatus("12 °C")
        compose.onNodeWithTag("release-v2-weather-region").assertTextContains("Владивосток", substring = true)
        compose.onNodeWithTag("release-v2-weather-source").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-weather-receipt").assertExists().assertTextContains("Получено",substring=true)
    }
}
